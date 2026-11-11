pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "fixtures"
include(":clean", ":clean2", ":risky", ":analytics", ":ads", ":sdk_crashlytics", ":sdk_sentry", ":sdk_mixpanel", ":sdk_amplitude", ":sdk_appsflyer", ":sdk_adjust", ":sdk_facebook", ":sdk_onesignal", ":sdk_applovin", ":sdk_unityads", ":sdk_stripe")
