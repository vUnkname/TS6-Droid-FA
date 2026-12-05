package dev.tsdroid.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerPickApkTest {

    private val release = listOf(
        "SHA256SUMS.txt",
        "TS6_Droid_Han-2.2.0-arm64-v8a.apk",
        "TS6_Droid_Han-2.2.0-armeabi-v7a.apk",
        "TS6_Droid_Han-2.2.0-universal.apk",
        "TS6_Droid_Han-2.2.0-x86.apk",
        "TS6_Droid_Han-2.2.0-x86_64.apk",
    )

    @Test
    fun `picks the APK for the most preferred ABI`() {
        assertEquals(
            "TS6_Droid_Han-2.2.0-arm64-v8a.apk",
            UpdateChecker.pickApkAsset(release, listOf("arm64-v8a", "armeabi-v7a", "armeabi")),
        )
    }

    @Test
    fun `x86 does not match the x86_64 APK`() {
        assertEquals("TS6_Droid_Han-2.2.0-x86.apk", UpdateChecker.pickApkAsset(release, listOf("x86")))
        assertEquals(
            "TS6_Droid_Han-2.2.0-x86_64.apk",
            UpdateChecker.pickApkAsset(release, listOf("x86_64", "x86", "arm64-v8a")),
        )
    }

    @Test
    fun `falls back to the next ABI and then to the universal APK`() {
        val noArm64 = release - "TS6_Droid_Han-2.2.0-arm64-v8a.apk"
        assertEquals(
            "TS6_Droid_Han-2.2.0-armeabi-v7a.apk",
            UpdateChecker.pickApkAsset(noArm64, listOf("arm64-v8a", "armeabi-v7a")),
        )
        assertEquals("TS6_Droid_Han-2.2.0-universal.apk", UpdateChecker.pickApkAsset(release, listOf("riscv64")))
    }

    @Test
    fun `a release with one APK and no ABI in its name still works`() {
        assertEquals(
            "TS6_Droid_Han-2.1.9.apk",
            UpdateChecker.pickApkAsset(listOf("TS6_Droid_Han-2.1.9.apk", "TS6_Droid_Han-2.1.9.apk.sha256"), listOf("arm64-v8a")),
        )
    }

    @Test
    fun `no APK gives null`() {
        assertNull(UpdateChecker.pickApkAsset(listOf("SHA256SUMS.txt"), listOf("arm64-v8a")))
    }
}
