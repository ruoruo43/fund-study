package app.lumos.fund

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class EmbeddedTest {
    private fun sample(count: Int, first:String="fund.sqlite"): ByteArray {
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { zip->
            repeat(count) { i->
                val path=if(i==0)first else "figures/"+i.toString(16).padStart(24,'0')+".png"
                zip.putNextEntry(ZipEntry(path))
                zip.write("synthetic asset".toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test fun verifiedBundleReadsEveryFileAndReportsProgress(){
        val pack=sample(EXPECTED_LIBRARY_FILES)
        val folder=Files.createTempDirectory("study-test").toFile()
        try {
            val steps=mutableListOf<Int>()
            unpackLibrary(pack.inputStream(),digest(pack),folder){steps.add(it)}
            assertEquals(EXPECTED_LIBRARY_FILES,folder.walkTopDown().count{it.isFile})
            assertEquals("synthetic asset",folder.resolve("fund.sqlite").readText())
            assertEquals(steps.sorted().distinct(),steps)
            assertEquals(97,steps.last())
        } finally {folder.deleteRecursively()}
    }

    @Test fun damagedOrUnsafePackagesCannotBeActivated(){
        val pack=sample(EXPECTED_LIBRARY_FILES)
        val missing=sample(5)
        val stray=sample(1,"notes/private.db")
        val changed=pack.copyOf().also { it[it.lastIndex]=1 }
        for((bytes,hash) in listOf(pack to "0".repeat(64),missing to digest(missing),
                stray to digest(stray),changed to digest(pack))){
            val folder=Files.createTempDirectory("rejected-test").toFile()
            try{
                val failure=runCatching{unpackLibrary(bytes.inputStream(),hash,folder){}}
                assertTrue(failure.isFailure)
                assertFalse(folder.resolve("notes").exists())
            }finally{folder.deleteRecursively()}
        }
    }

    @Test fun incompleteLibraryIsNotPresentedAsAnEmptyInstallation() {
        assertFalse(needsLibraryInstall(false, false))
        assertTrue(needsLibraryInstall(false, true))
        assertTrue(needsLibraryInstall(true, true))
        val error = runCatching { needsLibraryInstall(true, false) }.exceptionOrNull()
        assertTrue(error is UserError && "不要卸载" in error.explanation)
    }
}
