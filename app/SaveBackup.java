package org.gmrunner.app;

import java.io.*;
import java.util.zip.*;
import java.nio.file.Files;

final class SaveBackup {
    // The game stores small .wario files directly under its save directory.
    static String create(File root) {
        if(root==null) return "Storage is unavailable.";
        File[] saves=new File(root,"Saves/FB3").listFiles(f->f.isFile() &&
                f.getName().endsWith(".wario") && !Files.isSymbolicLink(f.toPath()));
        if(saves==null || saves.length==0) return "No saved progress yet.";
        File dir=new File(root,"Backups");
        File temp=null;
        try {
            Files.createDirectories(dir.toPath());
            temp=File.createTempFile("fb3-",".part",dir);
            try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(temp))) {
                for(File f:saves) {
                    zip.putNextEntry(new ZipEntry(f.getName()));
                    Files.copy(f.toPath(),zip);
                    zip.closeEntry();
                }
            }
            File archive=new File(dir,"FB3-"+System.currentTimeMillis()+".zip");
            Files.move(temp.toPath(),archive.toPath());
            return "Saved "+saves.length+" files to Backups/"+archive.getName();
        } catch(IOException ex) {
            return "Backup failed. Check available storage.";
        } finally {
            if(temp!=null && temp.exists()) temp.delete();
        }
    }
}
