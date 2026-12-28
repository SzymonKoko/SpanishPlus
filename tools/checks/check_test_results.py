"""Fails unless the test reports in a directory show that tests ran and passed.

Gradle can report success without running any test, for example when the emulator is not visible to the test
runner. This reads the JUnit XML files that both unit tests and emulator tests leave behind:

    python tools/checks/check_test_results.py app/build/test-results/testDebugUnitTest --require BundledCatalogTest
    python tools/checks/check_test_results.py app/build/outputs/androidTest-results/connected

Needs only the Python standard library.
"""

import argparse
import sys
import xml.etree.ElementTree as ElementTree
from pathlib import Path


def main() -> int:
    parser = argparse.ArgumentParser(description="Check that tests ran and passed.")
    parser.add_argument("directory", type=Path, help="directory with TEST-*.xml files, searched recursively")
    parser.add_argument("--require", action="append", default=[], metavar="CLASS", help="test class that must have run")
    arguments = parser.parse_args()

    passed = failed = skipped = 0
    classes_run = set()
    for report in sorted(arguments.directory.rglob("TEST-*.xml")):
        for case in ElementTree.parse(report).getroot().iter("testcase"):
            if case.find("skipped") is not None:
                skipped += 1
                continue
            classes_run.add(case.get("classname", "").rsplit(".", 1)[-1])
            if case.find("failure") is not None or case.find("error") is not None:
                failed += 1
            else:
                passed += 1

    print(f"Tests: {passed} passed, {failed} failed, {skipped} skipped")
    problems = [f"required test class did not run: {name}" for name in arguments.require if name not in classes_run]
    if passed + failed == 0:
        problems.insert(0, f"no test ran, looked in {arguments.directory}")
    if failed:
        problems.append("some tests failed")
    for problem in problems:
        print(f"ERROR: {problem}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
