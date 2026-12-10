plugins {
    application
}

dependencies {
    implementation(project(":server:modules:m04-interpersonal-base"))
    implementation(project(":server:modules:m05-textual-base"))
    implementation(project(":server:modules:m06-experiential-base"))
    implementation(project(":server:modules:m07-logical-base"))
    implementation("org.postgresql:postgresql:42.7.12")
}

application {
    mainClass.set("llg.application.Main")
}

tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("postgres") }
}

tasks.register<Test>("postgresTest") {
    description = "Runs the PostgreSQL persistence acceptance test against the configured database."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("postgres") }
    systemProperty("llg.applicationClasspath", sourceSets.main.get().runtimeClasspath.asPath)
    outputs.upToDateWhen { false }
}
