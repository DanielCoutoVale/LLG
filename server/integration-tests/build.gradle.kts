dependencies {
    testImplementation(project(":server:modules:m04-interpersonal-base"))
    testImplementation(project(":server:modules:m05-textual-base"))
    testImplementation(project(":server:modules:m06-experiential-base"))
    testImplementation(project(":server:modules:m07-logical-base"))
    testImplementation("com.h2database:h2:2.3.232")
}

tasks.named<Test>("test") {
    inputs.files(rootProject.subprojects.map { project ->
        project.fileTree("src/main/java") { include("**/*.java") }
    })
    val projectDependencies = providers.provider {
        rootProject.subprojects.flatMap { project ->
            listOfNotNull(
                project.configurations.findByName("compileClasspath"),
                project.configurations.findByName("runtimeClasspath")
            ).flatMap { configuration ->
                configuration.allDependencies.withType<ProjectDependency>().map { dependency ->
                    "${project.path} ${dependency.path}"
                }
            }
        }.distinct().sorted().joinToString("\n")
    }
    inputs.property("llg.projectDependencies", projectDependencies)
    doFirst {
        systemProperty("llg.projectDependencies", projectDependencies.get())
    }
}
