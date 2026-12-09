name: Build MultiKey Client JAR

on:
  push:
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest

    steps:
      - name: Checkout repository
        uses: actions/checkout@v4

      - name: Unzip source code
        run: |
          for f in *.zip; do
            unzip -o "$f"
          done

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'

      - name: Set up Gradle 9.2.1
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '9.2.1'

      - name: Compile and remap mod JAR
        working-directory: multikey-client
        run: gradle build --no-daemon

      - name: Upload compiled JAR
        uses: actions/upload-artifact@v4
        with:
          name: multikey-client-1.21.11-jar
          path: |
            multikey-client/build/libs/multikey-client-*.jar
            !multikey-client/build/libs/*-sources.jar
            !multikey-client/build/libs/*-dev.jar
            
