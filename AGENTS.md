# Android 版本规则

本项目以 version.properties 作为唯一版本来源。当前基线为 0.0.6，versionCode 为 6。
后续非重大更新发布时只递增最末一位，例如 0.0.6 → 0.0.7。versionCode 同步递增。
先单独运行 ./gradlew bumpPatch，再另起一次构建。同一次更新中的修改、验证和重建无需重复升版。
