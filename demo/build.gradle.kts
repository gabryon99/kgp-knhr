//import me.gabryon.kgp.hotReload

plugins {
    kotlin("multiplatform")
//    `native-hot-reload`
}

repositories {
    mavenCentral()
}

//val macOsOrcRuntime = "/Users/Gabriele.Pappalardo/hack/work/llvm-project/build/lib/clang/22/lib/darwin/liborc_rt_osx.a"
//
//kotlin {
//    macosArm64 {
//        hotReload {
//            serverPort = 5566
//            orcRuntimeFile = file(macOsOrcRuntime)
//        }
//    }
//}
