/*
 *  Copyright (c) 2022 ZF Friedrichshafen AG
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       ZF Friedrichshafen AG - Initial API and Implementation
 *
 */

package org.eclipse.edc.connector.controlplane.services.policydefinition;

import org.eclipse.edc.connector.controlplane.contract.spi.offer.store.ContractDefinitionStore;
import org.eclipse.edc.connector.controlplane.policy.spi.PolicyDefinition;
import org.eclipse.edc.connector.controlplane.policy.spi.observe.PolicyDefinitionObservable;
import org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore;
import org.eclipse.edc.connector.controlplane.services.query.QueryValidator;
import org.eclipse.edc.connector.controlplane.services.spi.policydefinition.PolicyDefinitionService;
import org.eclipse.edc.policy.engine.spi.PolicyEngine;
import org.eclipse.edc.policy.engine.spi.plan.PolicyEvaluationPlan;
import org.eclipse.edc.policy.model.AndConstraint;
import org.eclipse.edc.policy.model.AtomicConstraint;
import org.eclipse.edc.policy.model.Constraint;
import org.eclipse.edc.policy.model.Expression;
import org.eclipse.edc.policy.model.LiteralExpression;
import org.eclipse.edc.policy.model.MultiplicityConstraint;
import org.eclipse.edc.policy.model.OrConstraint;
import org.eclipse.edc.policy.model.Policy;
import org.eclipse.edc.policy.model.XoneConstraint;
import org.eclipse.edc.spi.query.QuerySpec;
import org.eclipse.edc.spi.result.ServiceResult;
import org.eclipse.edc.transaction.spi.TransactionContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

import static java.lang.String.format;
import static org.eclipse.edc.connector.controlplane.policy.spi.store.PolicyDefinitionStore.POLICY_NOT_FOUND;
import static org.eclipse.edc.participantcontext.spi.types.ParticipantResource.filterByParticipantContextId;
import static org.eclipse.edc.spi.query.Criterion.criterion;

public class PolicyDefinitionServiceImpl implements PolicyDefinitionService {

    private final TransactionContext transactionContext;
    private final PolicyDefinitionStore policyStore;
    private final ContractDefinitionStore contractDefinitionStore;
    private final PolicyDefinitionObservable observable;
    private final QueryValidator queryValidator;
    private final PolicyEngine policyEngine;

    private final boolean validatePolicy;


    public PolicyDefinitionServiceImpl(TransactionContext transactionContext, PolicyDefinitionStore policyStore,
                                       ContractDefinitionStore contractDefinitionStore, PolicyDefinitionObservable observable,
                                       PolicyEngine policyEngine, QueryValidator queryValidator, boolean validatePolicy) {
        this.transactionContext = transactionContext;
        this.policyStore = policyStore;
        this.contractDefinitionStore = contractDefinitionStore;
        this.observable = observable;
        this.policyEngine = policyEngine;
        this.queryValidator = queryValidator;
        this.validatePolicy = validatePolicy;
    }

    @Override
    public PolicyDefinition findById(String participantContextId, String policyId) {
        return transactionContext.execute(() ->
                policyStore.findById(participantContextId, policyId));
    }

    @Override
    public ServiceResult<List<PolicyDefinition>> search(QuerySpec query) {
        return queryValidator.validate(query)
                .flatMap(validation -> validation.failed()
                        ? ServiceResult.badRequest(format("Error validating schema: %s", validation.getFailureDetail()))
                        : ServiceResult.success(queryPolicyDefinitions(query))
                );
    }

    @Override
    public @NotNull ServiceResult<PolicyDefinition> deleteById(String participantContextId, String policyId) {
        return transactionContext.execute(() -> {
            var policyDefinition = policyStore.findById(participantContextId, policyId);
            if (policyDefinition == null) {
                return ServiceResult.notFound(format(POLICY_NOT_FOUND, policyId));
            }

            // only contract definitions of the same participant context can reference the policy
            var participantFilter = filterByParticipantContextId(participantContextId);
            var contractFilter = criterion("contractPolicyId", "=", policyId);
            var accessFilter = criterion("accessPolicyId", "=", policyId);

            var queryContractPolicyFilter = QuerySpec.Builder.newInstance().filter(contractFilter).filter(participantFilter).limit(1).build();
            try (var contractDefinitionOnPolicy = contractDefinitionStore.findAll(queryContractPolicyFilter)) {
                if (contractDefinitionOnPolicy.findAny().isPresent()) {
                    return ServiceResult.conflict(format("PolicyDefinition %s cannot be deleted as it is referenced by at least one contract definition", policyId));
                }
            }

            var queryAccessPolicyFilter = QuerySpec.Builder.newInstance().filter(accessFilter).filter(participantFilter).limit(1).build();
            try (var accessDefinitionOnPolicy = contractDefinitionStore.findAll(queryAccessPolicyFilter)) {
                if (accessDefinitionOnPolicy.findAny().isPresent()) {
                    return ServiceResult.conflict(format("PolicyDefinition %s cannot be deleted as it is referenced by at least one contract definition", policyId));
                }
            }

            var deleted = policyStore.delete(participantContextId, policyId);
            deleted.onSuccess(pd -> observable.invokeForEach(l -> l.deleted(pd)));
            return ServiceResult.from(deleted);
        });
    }

    @Override
    public @NotNull ServiceResult<PolicyDefinition> create(PolicyDefinition policyDefinition) {
        return transactionContext.execute(() -> validatePolicyDefinition(policyDefinition)
                .compose(s -> {
                    var saveResult = policyStore.create(policyDefinition);
                    saveResult.onSuccess(v -> observable.invokeForEach(l -> l.created(policyDefinition)));
                    return ServiceResult.from(saveResult);
                }));
    }


    @Override
    public ServiceResult<PolicyDefinition> update(PolicyDefinition policyDefinition) {
        return transactionContext.execute(() -> validatePolicyDefinition(policyDefinition)
                .compose(s -> {
                    var updateResult = policyStore.update(policyDefinition);
                    updateResult.onSuccess(p -> observable.invokeForEach(l -> l.updated(p)));
                    return ServiceResult.from(updateResult);
                }));
    }

    @Override
    public ServiceResult<Void> validate(Policy policy) {
        var validationResult = policyEngine.validate(policy);
        if (validationResult.failed()) {
            return ServiceResult.badRequest(validationResult.getFailureMessages());
        }
        return ServiceResult.success();
    }

    @Override
    public ServiceResult<PolicyEvaluationPlan> createEvaluationPlan(String scope, Policy policy) {
        return ServiceResult.success(policyEngine.createEvaluationPlan(scope, policy));
    }

    private ServiceResult<Void> validatePolicyDefinition(PolicyDefinition policyDefinition) {
        if (validatePolicy) {
            return validate(policyDefinition.getPolicy());
        }
        return ServiceResult.success();
    }

    private List<PolicyDefinition> queryPolicyDefinitions(QuerySpec query) {
        return transactionContext.execute(() -> {
            try (var stream = policyStore.findAll(query)) {
                return stream.toList();
            }
        });
    }

    private Map<Class<?>, List<Class<?>>> getSubtypeMap() {
        return Map.of(
                Constraint.class, List.of(MultiplicityConstraint.class, AtomicConstraint.class),
                MultiplicityConstraint.class, List.of(AndConstraint.class, OrConstraint.class, XoneConstraint.class),
                Expression.class, List.of(LiteralExpression.class)
        );
    }
}
