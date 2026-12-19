import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public final class ApplyAT {
    private static final int ACCESS_MASK =
            Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_PRIVATE;

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("usage: ApplyAT <in.jar> <out.jar> <accesstransformer.cfg>");
            System.exit(2);
        }
        File in = new File(args[0]);
        File out = new File(args[1]);
        Map<String, Set<String>> methods = new HashMap<>();
        Set<String> classes = new HashSet<>();
        for (String raw : Files.readAllLines(new File(args[2]).toPath(), StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s+");
            int i = 0;
            while (i < parts.length && (parts[i].startsWith("public") || parts[i].startsWith("protected")
                    || parts[i].startsWith("private") || parts[i].equals("f") || parts[i].equals("-f"))) {
                i++;
            }
            if (i >= parts.length) {
                continue;
            }
            String owner = parts[i].replace('.', '/');
            if (i == parts.length - 1) {
                classes.add(owner);
            } else {
                String member = parts[i + 1];
                String desc = i + 2 < parts.length ? parts[i + 2] : null;
                int paren = member.indexOf('(');
                if (desc == null && paren > 0) {
                    desc = member.substring(paren);
                    member = member.substring(0, paren);
                }
                if (desc != null) {
                    methods.computeIfAbsent(owner, k -> new HashSet<>())
                            .add(member + " " + desc);
                }
            }
        }

        try (JarFile jar = new JarFile(in);
             JarOutputStream jos = new JarOutputStream(new FileOutputStream(out))) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    jos.putNextEntry(new JarEntry(entry.getName()));
                    jos.closeEntry();
                    continue;
                }
                byte[] bytes;
                try (InputStream stream = jar.getInputStream(entry)) {
                    bytes = stream.readAllBytes();
                }
                if (entry.getName().endsWith(".class")) {
                    bytes = transform(bytes, methods, classes);
                }
                jos.putNextEntry(new JarEntry(entry.getName()));
                jos.write(bytes);
                jos.closeEntry();
            }
        }
        System.out.println("wrote " + out + " (" + out.length() / (1024 * 1024) + " MB)");
    }

    private static byte[] transform(byte[] bytes, Map<String, Set<String>> methods,
            Set<String> classes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        String ownerName = reader.getClassName();
        Set<String> wanted = methods.get(ownerName);
        boolean widenClass = classes.contains(ownerName);
        if (wanted == null && !widenClass) {
            reader.accept(writer, 0);
            return writer.toByteArray();
        }
        ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName,
                    String[] interfaces) {
                if (widenClass) {
                    access = (access & ~ACCESS_MASK) | Opcodes.ACC_PUBLIC;
                }
                super.visit(version, access, name, signature, superName, interfaces);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature,
                    String[] exceptions) {
                if (wanted != null && wanted.contains(name + " " + desc)) {
                    access = (access & ~ACCESS_MASK) | Opcodes.ACC_PUBLIC;
                }
                return super.visitMethod(access, name, desc, signature, exceptions);
            }
        };
        reader.accept(visitor, 0);
        return writer.toByteArray();
    }
}
