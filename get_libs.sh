#!/bin/bash
# Fetches the libraries from Maven Central and checks them. The Android build needs only the first part; "./get_libs.sh desktop" adds the test parts.
set -e; cd "$(dirname "$0")"; mkdir -p lib/desktop lib/android; M=https://repo1.maven.org/maven2
get() { [ -f "$1" ] || curl -sSfL --retry 6 --retry-delay 5 --retry-all-errors -o "$1" "$M/$2"; echo "$3  $1" | sha256sum -c --quiet; }
get lib/desktop/gdx-1.14.2.jar com/badlogicgames/gdx/gdx/1.14.2/gdx-1.14.2.jar a835710bb135c2c687723b9474d5620f8158af90a96e07ce492f6169d7eee8cc
get lib/desktop/gdx-jnigen-loader-2.5.2.jar com/badlogicgames/gdx/gdx-jnigen-loader/2.5.2/gdx-jnigen-loader-2.5.2.jar df81f23cfd6785c52d35e108eeaa3930f559d4d2770a6102e75ca7bfa6f9f27a
get lib/android/gdx-backend-android-1.14.2.aar com/badlogicgames/gdx/gdx-backend-android/1.14.2/gdx-backend-android-1.14.2.aar a87d9cb6458580cc97c9e3c4ba45b7c09524315205999d3dadea6d1fac6eab1d
get lib/android/gdx-platform-1.14.2-natives-arm64-v8a.jar com/badlogicgames/gdx/gdx-platform/1.14.2/gdx-platform-1.14.2-natives-arm64-v8a.jar 222cabc63ba717d1f8937c4e2236eea48a6b5b66d98a40487f2065aea398dc5a
get lib/android/gdx-platform-1.14.2-natives-armeabi-v7a.jar com/badlogicgames/gdx/gdx-platform/1.14.2/gdx-platform-1.14.2-natives-armeabi-v7a.jar df92a05c766bb5c0e811ae13f440969f3f635f1341962c332ad903f6ec467416
get lib/android/gdx-platform-1.14.2-natives-x86_64.jar com/badlogicgames/gdx/gdx-platform/1.14.2/gdx-platform-1.14.2-natives-x86_64.jar d8a573ef6350008ac44e1231d0499b848d64cf3b468f663189ad94f0d51fc3fe
get lib/android/android-all-14.jar org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar 6be2218c6a53fe3c57bc22ebdc723edcb7270a8a6f187545708aa5c0ed813977
[ -f lib/android/gdx-backend-android.jar ] || (cd lib/android && unzip -p gdx-backend-android-1.14.2.aar classes.jar > gdx-backend-android.jar)
[ "$1" = desktop ] || exit 0
get lib/desktop/gdx-backend-lwjgl3-1.14.2.jar com/badlogicgames/gdx/gdx-backend-lwjgl3/1.14.2/gdx-backend-lwjgl3-1.14.2.jar 86a046655217882372381b285728e14b17e2020abbc63bf019847b6eb21cf56a
get lib/desktop/gdx-platform-1.14.2-natives-desktop.jar com/badlogicgames/gdx/gdx-platform/1.14.2/gdx-platform-1.14.2-natives-desktop.jar f4847981d27c6524a30f5665036ec8c11f48c8eda7610bb63f742de95ffe1970
get lib/desktop/jlayer-1.0.1-gdx.jar com/badlogicgames/jlayer/jlayer/1.0.1-gdx/jlayer-1.0.1-gdx.jar aabcdedc2e3fa41c4e138870523d743337f189931080630ba1a2285538cd00fb
get lib/desktop/jorbis-0.0.17.jar org/jcraft/jorbis/0.0.17/jorbis-0.0.17.jar e067f29a3701426b67ed973036949c6e58ca5bb53eef7240b2e71e286d252a9e
get lib/desktop/lwjgl-3.3.3.jar org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar dc9c7b2d48e8396d68895f8902ffa01e46253de44dfe927533ff09457ebfeec4
get lib/desktop/lwjgl-3.3.3-natives-linux.jar org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux.jar e663738c519a06f6d659882fa8e4e09af7f10e921929ee5cc54a7587f62ed4c9
get lib/desktop/lwjgl-glfw-3.3.3.jar org/lwjgl/lwjgl-glfw/3.3.3/lwjgl-glfw-3.3.3.jar bedc757fd2b1b255146db26b74b9cbd1fcf5644b89b47b104fa721c741604259
get lib/desktop/lwjgl-glfw-3.3.3-natives-linux.jar org/lwjgl/lwjgl-glfw/3.3.3/lwjgl-glfw-3.3.3-natives-linux.jar b8306062b17741f34269088751421f1ac21a597bfbbd0c6c61226301cde744b8
get lib/desktop/lwjgl-jemalloc-3.3.3.jar org/lwjgl/lwjgl-jemalloc/3.3.3/lwjgl-jemalloc-3.3.3.jar e99e31269e6678a4bfc62ef24c50a481c01cbdd004861ece9a59ba12768c6516
get lib/desktop/lwjgl-jemalloc-3.3.3-natives-linux.jar org/lwjgl/lwjgl-jemalloc/3.3.3/lwjgl-jemalloc-3.3.3-natives-linux.jar 4e4a13d7015d42605bbcf7ef9faead46deac6409e4377a8ed4aea815f14634b3
get lib/desktop/lwjgl-openal-3.3.3.jar org/lwjgl/lwjgl-openal/3.3.3/lwjgl-openal-3.3.3.jar ae0e82767cacf08921f578fba9d84753ddeb00ceada0510a2b4a882be28fbf95
get lib/desktop/lwjgl-openal-3.3.3-natives-linux.jar org/lwjgl/lwjgl-openal/3.3.3/lwjgl-openal-3.3.3-natives-linux.jar 9030fed928a71eac2fdf4ce1643cc4ec724d8710e3b437bdce750bdc9e982b2a
get lib/desktop/lwjgl-opengl-3.3.3.jar org/lwjgl/lwjgl-opengl/3.3.3/lwjgl-opengl-3.3.3.jar 5062da750e5f7ec89e27e8b67b7d40fa8c4b16890159e35f828116ce6c8eca1e
get lib/desktop/lwjgl-opengl-3.3.3-natives-linux.jar org/lwjgl/lwjgl-opengl/3.3.3/lwjgl-opengl-3.3.3-natives-linux.jar d823a92c6a2810b5112da304dcc6abcd4cb102706f74f7e934a223cea2051250
get lib/desktop/lwjgl-stb-3.3.3.jar org/lwjgl/lwjgl-stb/3.3.3/lwjgl-stb-3.3.3.jar 0cff7aa46ea9d70fcc20857015293ea80fbf21adcac34600c84da9b81a44ca93
get lib/desktop/lwjgl-stb-3.3.3-natives-linux.jar org/lwjgl/lwjgl-stb/3.3.3/lwjgl-stb-3.3.3-natives-linux.jar c4489068ddc6dc44b103071943f801a2d076634d4b74db470927f84a308219e1
