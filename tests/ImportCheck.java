package org.gmrunner.app;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class ImportCheck {
    private static void check(boolean ok) { if(!ok) throw new AssertionError(); }
    private static final GameImport.Progress QUIET=(phase,percent)->{};
    private static void install(Path root,Path zip,GameImport.Progress progress) throws IOException {
        try(InputStream source=Files.newInputStream(zip);
            InputStream defaults=Files.newInputStream(Paths.get("gmrunner.ini"))) {
            GameImport.install(root.toFile(),source,defaults,progress);
        }
    }

    public static void main(String[] args) throws Exception {
        Path zip=Paths.get(args[0]), root=Files.createTempDirectory("fb3-import-check-");
        try {
            Path game=root.resolve("Game"), saves=root.resolve("Saves/FB3");
            Files.createDirectories(saves);
            Files.write(saves.resolve("night.wario"),new byte[]{13});
            for(String path:Arrays.asList("../file","/absolute","ok/../file","C:/escape","..\\file",".")) {
                try { GameImport.output(game,path); throw new AssertionError(path); }
                catch(GameImport.Problem expected) {}
            }
            check(GameImport.output(game,"abc/x").equals(game.resolve("abc/x")));
            try {
                GameImport.install(root.toFile(),new ByteArrayInputStream(new byte[1000]),
                        new ByteArrayInputStream(new byte[0]),QUIET);
                throw new AssertionError("Wrong file accepted");
            } catch(GameImport.Problem expected) {}
            check(!Files.exists(game) && !Files.exists(root.resolve(".fb3-import-v1")));
            Files.createDirectories(root.resolve(".fb3-import-v1/Game/partial"));
            int[] last={0};
            install(root,zip,(phase,percent)->{
                check(percent>=last[0] && percent<=100);
                last[0]=percent;
            });
            check(last[0]==99 && GameImport.installed(root.toFile()));
            check(Files.mismatch(Paths.get("gmrunner.ini"),game.resolve("gmrunner.ini"))==-1);
            int count=0;
            try(ZipFile original=new ZipFile(zip.toFile())) {
                Enumeration<? extends ZipEntry> entries=original.entries();
                while(entries.hasMoreElements()) {
                    ZipEntry e=entries.nextElement();
                    if(e.isDirectory()) continue;
                    Path dest=game.resolve(e.getName());
                    check(Files.size(dest)==e.getSize());
                    CRC32 crc=new CRC32();
                    try(InputStream in=Files.newInputStream(dest)) {
                        byte[] buffer=new byte[65536];
                        for(int n;(n=in.read(buffer))!=-1;) crc.update(buffer,0,n);
                    }
                    check(crc.getValue()==e.getCrc());
                    count++;
                }
            }
            System.out.println("Verified "+count+" original files and default configuration");
            Files.writeString(game.resolve("gmrunner.ini"),"map_a = vk_enter");
            install(root,zip,(phase,percent)->{ throw new AssertionError("Replaced working installation"); });
            Files.delete(game.resolve("audiogroup5.dat"));
            check(!GameImport.installed(root.toFile()));
            for(int stop:new int[]{2,62,99}) {
                try {
                    install(root,zip,(phase,percent)->{
                        if(percent>=stop) throw new InterruptedIOException();
                    });
                    throw new AssertionError("Cancellation ignored");
                } catch(InterruptedIOException expected) {}
                check(Files.readString(game.resolve("gmrunner.ini")).equals("map_a = vk_enter"));
                check(!Files.exists(root.resolve(".fb3-import-v1")));
                check(!GameImport.installed(root.toFile()));
            }
            install(root,zip,QUIET);
            check(GameImport.installed(root.toFile()));
            check(Files.readString(game.resolve("gmrunner.ini")).equals("map_a = vk_enter"));
            check(Files.readAllBytes(saves.resolve("night.wario"))[0]==13);
            try(var files=Files.list(root)) {
                check(files.anyMatch(f->f.getFileName().toString().startsWith("Game.incomplete-")));
            }
            System.out.println("Passed invalid paths, wrong file, cleanup, cancellation, repair, existing game, settings and saves");
        } finally {
            try(var files=Files.walk(root)) {
                for(Path path:files.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }
}
