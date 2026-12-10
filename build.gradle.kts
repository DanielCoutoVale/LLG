plugins { base }
subprojects {
    apply(plugin = "java-library")
    repositories { mavenCentral() }
    extensions.configure<JavaPluginExtension> { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
    dependencies { "testImplementation"("org.junit.jupiter:junit-jupiter:5.11.4"); "testRuntimeOnly"("org.junit.platform:junit-platform-launcher") }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
tasks.register("test") { dependsOn(subprojects.map { it.tasks.named("test") }) }
