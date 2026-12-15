/*
 *  Copyright (c) 2026 Think-it GmbH
 *
 *  This program and the accompanying materials are made available under the
 *  terms of the Apache License, Version 2.0 which is available at
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 *  SPDX-License-Identifier: Apache-2.0
 *
 *  Contributors:
 *       Think-it GmbH - initial API and implementation
 *
 */

package org.eclipse.edc.web.jersey;

import jakarta.servlet.Servlet;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

import java.io.IOException;
import java.util.function.Supplier;

/**
 * Servlet that creates the servlet it delegates to only when the web server initializes it, so that what the delegate
 * is built from can still change between its registration and the start of the web server.
 */
class DeferredServlet implements Servlet {

    private final Supplier<Servlet> factory;
    private volatile Servlet delegate;

    DeferredServlet(Supplier<Servlet> factory) {
        this.factory = factory;
    }

    @Override
    public void init(ServletConfig config) throws ServletException {
        var servlet = factory.get();
        servlet.init(config);
        delegate = servlet;
    }

    @Override
    public ServletConfig getServletConfig() {
        return delegate == null ? null : delegate.getServletConfig();
    }

    @Override
    public void service(ServletRequest request, ServletResponse response) throws ServletException, IOException {
        if (delegate == null) {
            throw new ServletException("Servlet has not been initialized");
        }
        delegate.service(request, response);
    }

    @Override
    public String getServletInfo() {
        return delegate == null ? "" : delegate.getServletInfo();
    }

    @Override
    public void destroy() {
        if (delegate != null) {
            delegate.destroy();
            delegate = null;
        }
    }
}
