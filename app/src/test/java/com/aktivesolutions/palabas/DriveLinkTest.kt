package com.aktivesolutions.palabas

import com.aktivesolutions.palabas.drive.DriveLink
import org.junit.Assert.assertEquals
import org.junit.Test

class DriveLinkTest {
    private val id = "1l_5RK28JRL19wpT22B-DY9We3TVXnnQQ"

    @Test fun fileLinks() {
        for (link in listOf(
            "https://drive.google.com/file/d/$id/view?usp=sharing",
            "https://drive.google.com/file/d/$id/view?usp=drive_link",
            "https://drive.google.com/file/d/$id",
            "https://drive.google.com/file/u/1/d/$id/preview",
            "https://drive.google.com/open?id=$id",
            "https://drive.google.com/open?id=$id&usp=drive_fs",
            "https://drive.google.com/uc?export=download&id=$id",
            "https://drive.usercontent.google.com/download?id=$id&export=download",
            "drive.google.com/file/d/$id/view",
            "HTTPS://Drive.Google.com/file/d/$id/view#t=3",
        )) assertEquals(link, DriveLink.File(id), DriveLink.parse(link))
    }

    @Test fun resourceKey() = assertEquals(
        DriveLink.File(id, "0-Ab_c"),
        DriveLink.parse("https://drive.google.com/file/d/$id/view?usp=sharing&resourcekey=0-Ab_c"),
    )

    @Test fun otherGoogleThings() {
        assertEquals(DriveLink.Folder, DriveLink.parse("https://drive.google.com/drive/folders/$id?usp=sharing"))
        assertEquals(DriveLink.Folder, DriveLink.parse("https://drive.google.com/drive/u/0/folders/$id"))
        assertEquals(DriveLink.Document, DriveLink.parse("https://docs.google.com/document/d/$id/edit"))
    }

    @Test fun notDrive() {
        for (link in listOf(
            "hello", "", "https://", "https://youtube.com/watch?v=abc", "https://drive.google.com/", "https://drive.google.com",
            "https://drive.google.com.evil.example/file/d/$id/view", "https://evil.example/drive.google.com/file/d/$id/view",
            "https://drive.google.com@evil.example/file/d/$id/view", "http://10.0.0.1/file/d/$id", "https://drive.google.com/open?id=../x",
        )) assertEquals(link, DriveLink.NotDrive, DriveLink.parse(link))
    }

    @Test fun splitsPastedText() {
        assertEquals(listOf("https://a/1", "https://a/2"), DriveLink.split("Watch: https://a/1\nhttps://a/2 , https://a/1"))
        assertEquals(listOf("no link here"), DriveLink.split(" no link here "))
        assertEquals(emptyList<String>(), DriveLink.split("  \n "))
    }
}
