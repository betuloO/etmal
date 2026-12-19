# Third-party notices

Etmal itself is licensed under the GNU General Public License v3.0 or later (see [LICENSE](LICENSE)).

The Etmal app (APK) includes the following third-party code. Both libraries are added automatically
by the Kotlin compiler; Etmal uses no other libraries.

| Component | Version | License | Copyright |
|---|---|---|---|
| [Kotlin standard library](https://github.com/JetBrains/kotlin) (`org.jetbrains.kotlin:kotlin-stdlib`) | 1.9.24 | Apache License 2.0 | © JetBrains s.r.o. and Kotlin Programming Language contributors |
| [JetBrains Java Annotations](https://github.com/JetBrains/java-annotations) (`org.jetbrains:annotations`) | 13.0 | Apache License 2.0 | © JetBrains s.r.o. |

The full license text is in [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt).

Not part of the app: the build uses the Gradle wrapper (`gradle/wrapper/`, Apache License 2.0) and,
only for tests, JUnit, Robolectric and AndroidX Test.
