/*
 * Copyright 2021 HyperDevs
 *
 * Copyright 2020 BQ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask
import java.time.Duration
import java.util.Properties

buildscript {
    repositories {
        mavenCentral()
        google()
    }

    dependencies {
        classpath(libs.kotlin.gradle)
    }
}

plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
    groovy
    `maven-publish`
    signing
    alias(libs.plugins.detekt)
    alias(libs.plugins.versionsUpdate)
    alias(libs.plugins.nmcp.publisher)
    alias(libs.plugins.nmcp.aggregation)
}

apply(plugin = libs.plugins.versionsUpdate.get().pluginId)

repositories {
    mavenCentral()
    google()
}

dependencies {
    implementation(localGroovy())

    compileOnly(libs.android.buildTools)


    implementation(libs.kotlin.stdlib)
    implementation(libs.bundles.moshi)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.okhttp3)
    implementation(libs.dotenvKotlin)
    implementation(libs.xerces)

    testImplementation(gradleTestKit())
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)

    detektPlugins(libs.detekt.formatting)

    nmcpAggregation(project(":"))
}

java {
    sourceCompatibility = JavaVersion.toVersion(libs.versions.java.sdk.get())
    targetCompatibility = JavaVersion.toVersion(libs.versions.java.sdk.get())

    withJavadocJar()
    withSourcesJar()
}

tasks.javadoc {
    if (JavaVersion.current().isJava9Compatible) {
        (options as StandardJavadocDocletOptions).addBooleanOption("html5", true)
    }
}

detekt {
    toolVersion = libs.versions.detekt.get()
    config.setFrom(files("${project.rootDir}/config/detekt.yml"))
    autoCorrect = true
}

tasks {
    test {
        useJUnit()
        maxHeapSize = "1G"
    }

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        kotlinOptions {
            jvmTarget = libs.versions.java.sdk.get()
        }
    }

    val installGitHooks by registering(Copy::class) {
        val gitDir = File(rootProject.rootDir, ".git")
        enabled = gitDir.isDirectory
        val baseHooksDir = File(File(rootProject.rootDir, "scripts"), "hooks")
        from(File(baseHooksDir, "pre-commit"))
        into(File(gitDir, "hooks"))
        fileMode = 0b000_111_101_101 // 0755 in binary, it doesn't seem to work if I put 755 or 0755
    }

    // Install hooks automatically before building a new compilation
    // Idea from: https://gist.github.com/KenVanHoeylandt/c7a928426bce83ffab400ab1fd99054a
    if (File(rootProject.rootDir, ".git").isDirectory) {
        getByPath("compileKotlin").dependsOn(installGitHooks)
    }
}

val releaseVersion = providers.fileContents(layout.projectDirectory.file(".version"))
    .asText.get().trim()
require(Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)").matches(releaseVersion)) {
    ".version must contain a stable semantic version (major.minor.patch)"
}

fun localPublishingProperty(name: String) = providers
    .fileContents(layout.projectDirectory.file("publishing.properties"))
    .asText.map { text ->
        Properties().apply { load(text.reader()) }.getProperty(name)
    }

group = "io.github.hyperdevs-team"
version = releaseVersion

publishing {
    publications {
        // Edit the `pluginMaven` publication, which is the name for the default publication task of the `java-gradle-plugin`
        register<MavenPublication>("pluginMaven") {
            groupId = "io.github.hyperdevs-team"
            artifactId = "poeditor-android-gradle-plugin"
            version = releaseVersion

            pom {
                name.set("PoEditor Android Gradle Plug-in")
                description.set("Gradle plug-in that enables importing PoEditor localized strings directly to an Android project")
                url.set("https://github.com/hyperdevs-team/poeditor-android-gradle-plugin")
                inceptionYear.set("2016")

                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }

                organization {
                    name.set("HyperDevs")
                    url.set("https://github.com/hyperdevs-team")
                }

                issueManagement {
                    system.set("GitHub Issues")
                    url.set("https://github.com/hyperdevs-team/poeditor-android-gradle-plugin/issues")
                }

                scm {
                    connection.set("scm:git:git@github.com:hyperdevs-team/poeditor-android-gradle-plugin.git")
                    developerConnection.set("scm:git:ssh://github.com/hyperdevs-team/poeditor-android-gradle-plugin.git")
                    url.set("https://github.com/hyperdevs-team/poeditor-android-gradle-plugin.git")
                }

                developers {
                    developer {
                        name.set("Iván Martínez")
                        id.set("imartinez")
                        url.set("https://github.com/imartinez")
                        roles.set(listOf("Initial work"))
                    }

                    developer {
                        name.set("Adrián García")
                        id.set("adriangl")
                        url.set("https://github.com/adriangl")
                        roles.set(listOf("Maintainer"))
                    }
                }
            }
        }
    }
}

signing {
    val key = providers.environmentVariable("MAVEN_SIGNING_KEY")
        .orElse(localPublishingProperty("mavenSigningKey"))
        .orElse(providers.gradleProperty("mavenSigningKey")).orNull
    if (key != null) {
        val password = providers.environmentVariable("MAVEN_SIGNING_PASSWORD")
            .orElse(localPublishingProperty("mavenSigningPassword"))
            .orElse(providers.gradleProperty("mavenSigningPassword")).orNull
        useInMemoryPgpKeys(key, password)
    }
    sign(publishing.publications)
}

nmcpAggregation {
    centralPortal {
        username = providers.environmentVariable("MAVEN_CENTRAL_USERNAME")
            .orElse(localPublishingProperty("mavenCentralUsername"))
            .orElse(providers.gradleProperty("mavenCentralUsername"))
        password = providers.environmentVariable("MAVEN_CENTRAL_PASSWORD")
            .orElse(localPublishingProperty("mavenCentralPassword"))
            .orElse(providers.gradleProperty("mavenCentralPassword"))
        publishingType = "AUTOMATIC"
        publishingTimeout = Duration.ofHours(1)
    }
}
// Get only stable versions when running dependencyUpdates
tasks.withType<DependencyUpdatesTask> {
    fun isNonStable(version: String): Boolean {
        val stableKeyword = listOf("RELEASE", "FINAL", "GA").any { version.uppercase().contains(it) }
        val regex = "^[0-9,.v-]+(-r)?$".toRegex()
        val isStable = stableKeyword || regex.matches(version)
        return isStable.not()
    }

    rejectVersionIf {
        isNonStable(this.candidate.version) && !isNonStable(this.currentVersion)
    }
}
