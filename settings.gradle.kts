@file:Suppress("UnstableApiUsage", "AvoidApplyPluginMethod")

import com.github.burrunan.s3cache.AwsS3BuildCache

rootProject.name = "atlas"

apply("gradle/repositories.gradle.kts")

pluginManagement {
  repositories {
    google {
      mavenContent {
        includeGroupByRegex(".*android.*")
        includeGroupByRegex(".*google.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
      mavenContent { snapshotsOnly() }
    }
  }
}

plugins {
  id("com.github.burrunan.s3-build-cache") version "1.9.12"
  id("io.github.gmazzo.publications.report") version "1.4.2"
  id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val url = providers.environmentVariable("S3_BUILD_CACHE_ENDPOINT").filter(String::isNotBlank)
val cacheBucket = providers.environmentVariable("S3_BUILD_CACHE_BUCKET").filter(String::isNotBlank)

if (url.isPresent && cacheBucket.isPresent) {
  logger.lifecycle("Remote caching enabled")
  buildCache.remote<AwsS3BuildCache> {
    endpoint = url.get()
    bucket = cacheBucket.get()
    region = "auto"
    forcePathStyle = true
    isReducedRedundancy = false
    isPush = true
  }
} else {
  logger.warn("Remote caching disabled!")
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}
