#!/usr/bin/env python3
"""Generates the extra single-SDK fixture modules in apps/ from sdk-manifest.json (analytics, ads, clean, risky are hand-written)."""
import json, os
here = os.path.dirname(os.path.abspath(__file__))
m = json.load(open(os.path.join(here, "sdk-manifest.json")))
EXTRA = {"clean2": ["androidx.appcompat:appcompat:1.7.1", "com.google.android.material:material:1.13.0", "com.squareup.okhttp3:okhttp:5.4.0", "com.google.code.gson:gson:2.14.0", "androidx.work:work-runtime:2.11.0", "androidx.room:room-runtime:2.8.4"]}
mods = []
for a in m["apps"]:
    mod = a["module"]
    if mod not in ("clean", "analytics", "ads", "risky") and not mod.startswith("sdk_") and mod not in EXTRA: continue
    if mod in ("clean", "analytics", "ads", "risky"): mods.append(mod); continue
    deps = [a["dep"]] if "dep" in a else EXTRA[mod]
    d = os.path.join(here, "apps", mod); pkg = "fx." + mod.replace("_", "")
    os.makedirs(os.path.join(d, "src/main/java", *pkg.split(".")), exist_ok=True)
    open(os.path.join(d, "build.gradle.kts"), "w").write(f'''plugins {{ id("com.android.application") }}
android {{
    namespace = "{pkg}"; compileSdk = 36
    defaultConfig {{ applicationId = "{pkg}"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }}
    compileOptions {{ sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }}
}}
dependencies {{ {"; ".join(f'implementation("{x}")' for x in deps)} }}
''')
    open(os.path.join(d, "src/main/AndroidManifest.xml"), "w").write(f'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" xmlns:tools="http://schemas.android.com/tools">
    <application android:label="Fixture {mod}" android:allowBackup="false" tools:replace="android:allowBackup">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>
        </activity>
    </application>
</manifest>
''')
    open(os.path.join(d, "src/main/java", *pkg.split("."), "MainActivity.java"), "w").write(f'''package {pkg};
public class MainActivity extends android.app.Activity {{
    @Override protected void onCreate(android.os.Bundle b) {{ super.onCreate(b); }}
}}
''')
    mods.append(mod)
open(os.path.join(here, "apps", "settings.gradle.kts"), "w").write('''pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "fixtures"
''' + "include(" + ", ".join(f'":{x}"' for x in mods) + ")\n")
print("modules:", mods)
