plugins {
    `java-library`
}

dependencies {
    api(project(":lt:core"))
    api("edu.washington.cs.knowitall:openregex")

    testImplementation(testFixtures(project(":lt:core")))
}
