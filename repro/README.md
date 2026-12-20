# ViaFabricPlus tool mapping race

Use JDK 25. Put this directory next to clean ViaFabricPlus checkouts of `afbaa218` (base) and `85b7838a` (fixed). Each command builds the checkout's own JAR and launches two separate Fabric JVMs. No world, account, server or game window is needed.

```sh
(cd base && ./gradlew -I ../repro/mapping.gradle checkToolMappings -PexpectMappingRace)
(cd fixed && ./gradlew -I ../repro/mapping.gradle checkToolMappings)
```

The first launch checks that ordinary startup resolves `minecraft:stone` to block ID 1. The second holds only `MappingData1_20_5.load()` until 750 ms after entry into `ViaManagerImpl.onServerLoaded()`. The test orders the separate ViaBackwards entity consumer after the same dependency in both delayed runs to isolate tool conversion.

On the base, `-PexpectMappingRace` requires the specific null mapping failure through `blockJsonArrayToIds`. Other exceptions fail the check. Without that flag the delayed run must resolve stone after the mapping worker resumes. Each process exits at the translation future.

The init script builds the probe separately under `build/mappingProbe` and saves `startup-0.log` and `startup-750.log` there. A fresh temporary game directory is used for every launch. The script leaves the checkout's mod sources and packaged JAR untouched.
