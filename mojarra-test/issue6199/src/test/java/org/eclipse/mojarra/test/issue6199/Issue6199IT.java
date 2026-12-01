/*
 * Copyright (c) Contributors to Eclipse Foundation.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0, which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the
 * Eclipse Public License v. 2.0 are satisfied: GNU General Public License,
 * version 2 with the GNU Classpath Exception, which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 */
package org.eclipse.mojarra.test.issue6199;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.mojarra.test.base.BaseIT;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

/**
 * Two sibling c:forEach nested in the same row of an enclosing c:forEach, both including the same file, generate
 * distinct ids for their rows instead of failing the id uniqueness check.
 *
 * @see <a href="https://github.com/eclipse-ee4j/mojarra/issues/6199">issue 6199</a>
 */
class Issue6199IT extends BaseIT {

    @Test
    void testSiblingNestedIterationsIncludingSameFile() {
        open("siblings.xhtml");
        assertEquals("[a1.1][a1.2][b1.1][b1.2][a2.1][a2.2][b2.1][b2.2]",
                browser.findElement(By.id("form:rows")).getText());
    }
}
