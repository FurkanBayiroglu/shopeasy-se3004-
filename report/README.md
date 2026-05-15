# Reports & Deliverables

This folder holds the project's deliverable reports.

## `reflection.pdf`
Task 6 reflection report (2 pages). Discusses bugs each technique caught,
which approach paid off most per unit of effort, where the suite sits on
the test pyramid, and what an additional week would add.

## `jacoco-screenshot.png`  *(generate locally)*
**Not yet present.** After cloning, run:

```bash
mvn test
```

This produces a JaCoCo HTML report under
`target/site/jacoco/index.html`. Open it in a browser, take a
screenshot showing branch coverage of the **`shopeasy`** package — the
`ShoppingCart` row in particular should show ≥ 80% — and save it here
as `jacoco-screenshot.png`.

If you also want the PIT mutation-testing bonus (+5 pts), run:

```bash
mvn org.pitest:pitest-maven:mutationCoverage
```

A summary will appear under `target/pit-reports/`. The
`mutation-coverage.html` of that report is what the bonus task
expects you to inspect.
