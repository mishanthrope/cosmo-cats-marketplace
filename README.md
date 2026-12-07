# Cosmo Cats Marketplace

Spring Boot 3 (Java 21, Gradle) project for the KPI Java Web course.

## Requirements

- JDK 17+ to run Gradle. The build compiles and tests with a Java 21 toolchain;
  if no JDK 21 is installed, Gradle downloads one automatically.

## Run

```bash
./gradlew bootRun
```

The app starts on http://localhost:8080.

## Test

```bash
./gradlew test    # run tests
./gradlew build   # compile, test and package
```

Test report: `build/reports/tests/test/index.html`.
