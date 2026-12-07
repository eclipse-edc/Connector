/*
 *  Copyright (c) 2026 Metaform Systems, Inc.
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Metaform Systems, Inc. - initial API and implementation
 *
 */

package org.eclipse.edc.signaling.logic.authorization;

import org.eclipse.edc.connector.controlplane.dataplane.spi.instance.DataPlaneInstance;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorization;
import org.eclipse.edc.signaling.spi.authorization.SignalingAuthorizationRegistry;
import org.eclipse.edc.spi.monitor.Monitor;
import org.eclipse.edc.spi.result.ServiceResult;

/**
 * Handles the authorization profile of a Data Plane instance when it is registered and deleted, with the
 * {@link SignalingAuthorization} registered for the profile type: the profile is validated and prepared for storage
 * (e.g. its secrets are moved to the vault) before the registration, and released after the deletion.
 */
public class AuthorizationProfileHandler {

    private final SignalingAuthorizationRegistry signalingAuthorizationRegistry;
    private final Monitor monitor;

    public AuthorizationProfileHandler(SignalingAuthorizationRegistry signalingAuthorizationRegistry, Monitor monitor) {
        this.signalingAuthorizationRegistry = signalingAuthorizationRegistry;
        this.monitor = monitor;
    }

    /**
     * Validates the authorization profile of the given instance and prepares it for storage. An instance without a
     * profile is returned as is.
     *
     * @param instance the Data Plane instance
     * @return the instance to register, a bad request if the profile is invalid, an unexpected failure if it can't be
     *         prepared
     */
    public ServiceResult<DataPlaneInstance> prepare(DataPlaneInstance instance) {
        var profile = instance.getAuthorizationProfile();
        if (profile == null) {
            return ServiceResult.success(instance);
        }

        var authorization = signalingAuthorizationRegistry.findByType(profile.type());
        if (authorization == null) {
            return ServiceResult.badRequest("No signaling authorization is registered for the authorization profile type '%s'"
                    .formatted(profile.type()));
        }

        var validation = authorization.validate(instance.getParticipantContextId(), instance.getId(), profile);
        if (validation.failed()) {
            return ServiceResult.badRequest(validation.getFailureMessages());
        }

        // a valid profile that can't be prepared points to a problem of the runtime, e.g. the vault is not available
        var prepared = authorization.prepare(instance.getParticipantContextId(), instance.getId(), profile);
        if (prepared.failed()) {
            return ServiceResult.unexpected(prepared.getFailureMessages().toArray(String[]::new));
        }

        return ServiceResult.success(instance.toBuilder().authorizationProfile(prepared.getContent()).build());
    }

    /**
     * Releases what was prepared for the authorization profile of a deleted instance. A failure is logged, as the
     * instance is already deleted.
     *
     * @param instance the deleted Data Plane instance
     */
    public void release(DataPlaneInstance instance) {
        var profile = instance.getAuthorizationProfile();
        if (profile == null) {
            return;
        }
        var authorization = signalingAuthorizationRegistry.findByType(profile.type());
        if (authorization == null) {
            return;
        }
        authorization.release(instance.getParticipantContextId(), instance.getId(), profile)
                .onFailure(f -> monitor.warning("Failed to release the authorization profile of the deleted data plane %s: %s"
                        .formatted(instance.getId(), f.getFailureDetail())));
    }
}
