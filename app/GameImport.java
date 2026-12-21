package org.gmrunner.app;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;
import java.util.zip.*;

// Java-only so the same transaction can be exercised on a desktop with a disposable root.
final class GameImport {
    private static final long ZIP_BYTES=438961126L, UNPACKED_BYTES=468576881L;
    private static final String ZIP_SHA="8b92fff930e3f280e66e6281c4f7308a94093dbd9e62e7200159e92c06024c45";
    private static final String DATA_SHA="fe7ec56f1efebc0ba861a6de2fd1ec8d4d6363b534a11245ddd81c1b22d0cba1";
    private static final String STAGE=".fb3-import-v1";
    private static final String WRONG="Choose the original 2.2.4 Windows ZIP from Game Jolt. If it was interrupted, download it again.";
    static final class Problem extends IOException {
        Problem(String message) { super(message); }
    }
    interface Progress {
        void update(String phase,int percent) throws InterruptedIOException;
    }

    // Older installations came from install.py and have no import marker.
    static boolean installed(File root) {
        File game=new File(root,"Game");
        if(new File(game,"data.win").length()!=31994768L ||
                !new File(game,"gmrunner.ini").isFile()) return false;
        for(int i=1;i<=7;i++) if(new File(game,"audiogroup"+i+".dat").length()==0) return false;
        for(int i=1;i<=5;i++) if(new File(game,"leveldata"+i+".txt").length()==0) return false;
        File[] groups=game.listFiles(f->f.getName().startsWith("texgroup_") && f.isDirectory());
        if(groups==null) return false;
        int textures=0;
        for(File group:groups) {
            String[] files=group.list((dir,name)->name.endsWith(".yytex"));
            if(files!=null) textures+=files.length;
        }
        return textures>=206;
    }

    private static MessageDigest sha() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static String hex(MessageDigest digest) {
        StringBuilder text=new StringBuilder(64);
        for(byte b:digest.digest()) text.append(Integer.toHexString(256+(b&255)).substring(1));
        return text.toString();
    }

    // Never follow links or remove anything outside the importer's private scratch tree.
    static void discardStaging(File root) throws IOException {
        Path dir=new File(root,STAGE).toPath();
        if(!Files.exists(dir,LinkOption.NOFOLLOW_LINKS)) return;
        Files.walkFileTree(dir,new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path f,BasicFileAttributes a) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path d,IOException error) throws IOException {
                if(error!=null) throw error;
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static Path output(Path directory,String name) throws Problem {
        if(name.isEmpty() || name.contains("\\") || name.contains(":") || name.startsWith("/")
                || name.indexOf(0)>=0 || Arrays.asList(name.split("/")).contains(".."))
            throw new Problem(WRONG);
        Path result=directory.resolve(name).normalize();
        if(result.equals(directory) || !result.startsWith(directory)) throw new Problem(WRONG);
        return result;
    }

    private static void verify(InputStream source,File archive,byte[] buffer,Progress progress) throws IOException {
        MessageDigest digest=sha();
        long bytes=0;
        try(OutputStream out=new FileOutputStream(archive)) {
            for(int n;(n=source.read(buffer))!=-1;) {
                bytes+=n;
                if(bytes>ZIP_BYTES) throw new Problem(WRONG);
                digest.update(buffer,0,n);
                out.write(buffer,0,n);
                progress.update("Checking ZIP",(int)(bytes*50/ZIP_BYTES));
            }
        }
        if(bytes!=ZIP_BYTES || !ZIP_SHA.equals(hex(digest))) throw new Problem(WRONG);
    }

    private static void unpack(File archive,Path game,byte[] buffer,Progress progress) throws IOException {
        long bytes=0;
        MessageDigest data=sha();
        try(ZipFile zip=new ZipFile(archive)) {
            if(zip.size()!=229) throw new Problem(WRONG);
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement();
                String name=e.getName();
                Path destination=output(game,name);
                if(e.isDirectory()) continue;
                Files.createDirectories(destination.getParent());
                long before=bytes;
                CRC32 crc=new CRC32();
                try(InputStream in=zip.getInputStream(e);
                    OutputStream out=Files.newOutputStream(destination,StandardOpenOption.CREATE_NEW)) {
                    for(int n;(n=in.read(buffer))!=-1;) {
                        bytes+=n;
                        if(bytes>UNPACKED_BYTES) throw new Problem(WRONG);
                        crc.update(buffer,0,n);
                        if(name.equals("data.win")) data.update(buffer,0,n);
                        out.write(buffer,0,n);
                        progress.update("Unpacking game",50+(int)(bytes*49/UNPACKED_BYTES));
                    }
                }
                if(bytes-before!=e.getSize() || crc.getValue()!=e.getCrc()) throw new Problem(WRONG);
            }
        }
        if(bytes!=UNPACKED_BYTES || !DATA_SHA.equals(hex(data))) throw new Problem(WRONG);
    }

    // A single worker serializes startup checks, cleanup and imports. Caller owns both streams.
    static void install(File root,InputStream source,InputStream defaults,Progress progress) throws IOException {
        if(installed(root)) return;
        discardStaging(root);
        if(root.getUsableSpace()<ZIP_BYTES+UNPACKED_BYTES+32L*1024*1024)
            throw new Problem("Free at least 1 GB on the device, then try again.");
        File stage=new File(root,STAGE);
        File game=new File(stage,"Game"), live=new File(root,"Game"), archive=new File(stage,"source.zip");
        Files.createDirectory(stage.toPath());
        try {
            Files.createDirectory(game.toPath());
            byte[] buffer=new byte[256*1024];
            verify(source,archive,buffer,progress);
            unpack(archive,game.toPath(),buffer,progress);
            Files.delete(archive.toPath());
            File existing=new File(live,"gmrunner.ini");
            Path config=new File(game,"gmrunner.ini").toPath();
            if(Files.isRegularFile(existing.toPath(),LinkOption.NOFOLLOW_LINKS))
                Files.copy(existing.toPath(),config);
            else Files.copy(defaults,config);
            if(!installed(stage)) throw new Problem(WRONG);
            progress.update("Finishing import",99);
            // Preserve an incomplete older install as well as the separate Saves and Backups.
            File old=new File(root,"Game.incomplete-"+UUID.randomUUID());
            boolean repair=live.exists();
            if(repair) Files.move(live.toPath(),old.toPath(),StandardCopyOption.ATOMIC_MOVE);
            try {
                Files.move(game.toPath(),live.toPath(),StandardCopyOption.ATOMIC_MOVE);
            } catch(IOException error) {
                if(repair) Files.move(old.toPath(),live.toPath(),StandardCopyOption.ATOMIC_MOVE);
                throw error;
            }
        } finally {
            discardStaging(root);
        }
    }
}
