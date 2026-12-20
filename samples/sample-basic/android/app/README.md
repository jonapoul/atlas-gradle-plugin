# android:app

<!--region chart-->
![Dependency chart for :android:app](chart-d2.svg)

![Dependency chart for :android:app](chart-graphviz.svg)

![Legend](../../atlas/legend-graphviz.svg)

```mermaid
graph TD
  _android_app[":android:app"]
  _android_lib[":android:lib"]
  _java[":java"]
  _kotlin_jvm[":kotlin:jvm"]
  _kotlin_kmp[":kotlin:kmp"]
  _other[":other"]
  _android_app --> _android_lib
  _android_app --> _kotlin_kmp
  _android_lib --> _kotlin_jvm
  _android_lib --> _other
  _java --> _other
  _kotlin_kmp --> _java
  _kotlin_kmp --> _kotlin_jvm
```
<!--endregion-->