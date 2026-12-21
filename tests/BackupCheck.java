package org.gmrunner.app;

import java.nio.file.*;
import java.util.zip.ZipFile;

public final class BackupCheck {
    public static void main(String[] args) throws Exception {
        Path dir=Files.createTempDirectory("fb3-backup");
        Path save=Files.createDirectories(dir.resolve("Saves/FB3"));
        if(!SaveBackup.create(dir.toFile()).contains("No saved")) throw new AssertionError();
        Path slot=save.resolve("test.wario");
        Files.write(slot,new byte[]{42,19});
        Files.write(save.resolve("ignore.dat"),new byte[]{5});
        for(int i=0;i<2;i++) {
            String outcome=SaveBackup.create(dir.toFile());
            if(!outcome.startsWith("Saved 1")) throw new AssertionError(outcome);
            Thread.sleep(10);
        }
        var files=dir.resolve("Backups").toFile().listFiles();
        if(files==null || files.length!=2) throw new AssertionError();
        for(var f:files) try(ZipFile zip=new ZipFile(f)) {
            if(zip.size()!=1 || !java.util.Arrays.equals(Files.readAllBytes(slot),
                    zip.getInputStream(zip.getEntry("test.wario")).readAllBytes())) throw new AssertionError();
        }
        System.out.println("Save archives verified");
        try(var tree=Files.walk(dir)) {
            for(Path file:tree.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(file);
        }
    }
}
