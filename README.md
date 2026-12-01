# Mojarra 4.1.22: duplicate component id from sibling nested `c:forEach`

A minimal reproducer for a regression in Mojarra 4.1.22. Two sibling `c:forEach` loops nested in the same row of an
enclosing `c:forEach`, both `ui:include`-ing the same file, fail with
`IllegalStateException: Component ID … has already been found in the view`. The same page renders fine on 4.1.21.

## Run it

```
./gradlew run -PfacesVersion=4.1.22   # FAIL on siblings.xhtml, exit code 1
./gradlew run -PfacesVersion=4.1.21   # all PASS
```

This starts an embedded Tomcat 11 with Weld 6, GETs each page once, and prints PASS/FAIL per page:

```
Mojarra 4.1.22
  siblings.xhtml             HTTP 500  FAIL
    Component ID form:j_idt5 has already been found in the view.
  siblings-outermost.xhtml   HTTP 200  PASS
  siblings-distinct.xhtml    HTTP 200  PASS
```

- `siblings.xhtml`: the failing case.
- `siblings-outermost.xhtml`: the same two loops, not nested in an outer `c:forEach` (passes).
- `siblings-distinct.xhtml`: the same nesting, but each inner loop includes a different file (passes).

`mojarra-test/issueNNNN` holds the same case as a module in Mojarra's own `test/` layout.

## Description

Since 4.1.22, a view with two **sibling** `c:forEach` nested in the same row of an enclosing `c:forEach`, both `ui:include`-ing the **same file**, fails on the first GET:

```
java.lang.IllegalStateException: Component ID form:j_idt5 has already been found in the view.
    at com.sun.faces.util.Util.doCheckIdUniqueness(Util.java:1277)
    at com.sun.faces.util.Util.checkIdUniqueness(Util.java:1234)
    at com.sun.faces.application.view.FaceletPartialStateManagementStrategy.saveView(FaceletPartialStateManagementStrategy.java:754)
    at com.sun.faces.application.view.WriteBehindStateWriter.getState(WriteBehindStateWriter.java:290)
    ...
```

It works on 4.1.21. The colliding ids are generated ones (`j_idt…`), and the view declares no explicit ids that could clash.

## Reproducer

```xml
<h:form id="form">
    <c:forEach begin="1" end="2" var="outer">
        <c:forEach begin="1" end="2" var="a">
            <ui:include src="/WEB-INF/includes/item.xhtml"><ui:param name="label" value="a#{outer}.#{a}"/></ui:include>
        </c:forEach>
        <c:forEach begin="1" end="2" var="b">
            <ui:include src="/WEB-INF/includes/item.xhtml"><ui:param name="label" value="b#{outer}.#{b}"/></ui:include>
        </c:forEach>
    </c:forEach>
</h:form>
```

with `/WEB-INF/includes/item.xhtml`:

```xml
<ui:composition xmlns:h="jakarta.faces.html" xmlns:ui="jakarta.faces.facelets">
    <h:outputText value="[#{label}]"/>
</ui:composition>
```

Tomcat 11.0.29, Weld 6.0.4, Java 25, `PROJECT_STAGE` Production (the default).

| Page | 4.1.21 | 4.1.22 |
|---|---|---|
| the page above | 200 | **500 (duplicate id)** |
| the same two loops, not nested in an outer `c:forEach` | 200 | 200 |
| the same nesting, but each inner loop includes a different file | 200 | 200 |

A test module in this repo's `test/issueNNNN` layout is attached.

## Analysis

This looks like a gap in `IterationIds`, which arrived with #6194 ("Count Facelets unique ids per row of a c:forEach", 9185dae291):

- Inside a **nested** iteration, `count(...)` re-enters a slot or prefix state whenever its epoch differs from the current iteration's epoch, with `START = 0` (only the outermost iteration calls `touch`). The id is then `START + row`, qualified only by `path()`, which is the **row path of the enclosing iterations**.
- Two sibling inner iterations in the same outer row have different epochs but the **same `path()`**. The second one therefore restarts every slot and prefix it shares with the first one at 0. Sharing happens when they apply the same Facelet, because the slot counters are per `DefaultFacelet` and the prefixes are per hierarchy hash.
- Row *k* of the second loop then generates exactly the prefix and ids of row *k* of the first loop. `repeat()` doesn't help, because entering the new epoch resets `ROW` to `NO_ROW`, so `REPEAT` restarts at 0.
- The outermost case is unaffected because `stop()` moves the counters past all rows of an outermost iteration. Nested iterations skip that step by design, and rely on `path()` alone.

Possible fixes: qualify `path()` with something that tells sibling inner iterations of the same enclosing row apart, for example a per-row counter of inner iterations started (`_r0`, `_r0i1`, …). Alternatively, carry a slot's start over to the next sibling iteration of the same enclosing row instead of resetting it to 0.
