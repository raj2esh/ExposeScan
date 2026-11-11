# ExposeScan build environment (reuses the DocuSmart toolchain read-only; own Gradle home).
export ES=$HOME/RJ/ExposeScan
export TC=$HOME/RJ/DocuSmart/toolchain
export JAVA_HOME=$TC/jdk-21.0.13+9
export ANDROID_HOME=$TC/android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export GRADLE_USER_HOME=$ES/.gradle-home
export ANDROID_USER_HOME=$ES/.android-user-home
export REA_JADX_MCP_JAR=$ES/tools/engines/jadx-headless-mcp-0.7.1-all.jar
export PATH=$JAVA_HOME/bin:$TC/gradle-9.8.2/bin:$HOME/RJ/pkg/node/bin:$HOME/RJ/pkg/bin:$PATH
