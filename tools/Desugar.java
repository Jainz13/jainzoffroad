import java.io.*; import java.util.*; import java.util.zip.*; import jdk.internal.org.objectweb.asm.*;
/**
 * Android's runtime can't make Java lambdas by itself and the old dx tool doesn't convert them, so an app holding
 * one stops the moment it is reached. This turns every lambda into an ordinary small class.
 * java --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED tools/Desugar.java in.jar out.jar
 */
public class Desugar {
    static final int API = Opcodes.ASM8; static int made; static ZipOutputStream out;
    public static void main(String[] a) throws Exception {
        out = new ZipOutputStream(new FileOutputStream(a[1])); try (ZipFile z = new ZipFile(a[0])) { for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) { ZipEntry x = e.nextElement(); if (x.isDirectory()) continue; byte[] b = z.getInputStream(x).readAllBytes(); if (x.getName().endsWith(".class")) b = convert(b); put(x.getName(), b); } }
        out.close(); System.out.println(made + " lambdas turned into classes");
    }
    static void put(String n, byte[] b) throws IOException { out.putNextEntry(new ZipEntry(n)); out.write(b); out.closeEntry(); }
    static byte[] convert(byte[] b) throws IOException {
        ClassReader r = new ClassReader(b); final Set<String> open = new HashSet<>(); final boolean[] any = {false}; final String own = r.getClassName(); final boolean itf = (r.getAccess() & Opcodes.ACC_INTERFACE) != 0;
        r.accept(new ClassVisitor(API) { public MethodVisitor visitMethod(int ac, String n, String d, String s, String[] ex) { return new MethodVisitor(API) { public void visitInvokeDynamicInsn(String nm, String ds, Handle bsm, Object... g) { any[0] = true; if (!bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")) throw new RuntimeException("can't convert " + bsm + " in " + own); Handle h = (Handle) g[1]; if (h.getOwner().equals(own)) open.add(h.getName() + h.getDesc()); } }; } }, 0);
        if (!any[0]) return b;
        final ClassWriter w = new ClassWriter(0); final int[] n = {0};
        r.accept(new ClassVisitor(API, w) {
            public MethodVisitor visitMethod(int ac, String nm, String d, String s, String[] ex) {
                if ((ac & Opcodes.ACC_PRIVATE) != 0 && open.contains(nm + d)) { if (!nm.startsWith("lambda$")) throw new RuntimeException("private method reference " + own + "." + nm); ac &= ~Opcodes.ACC_PRIVATE; if (itf) ac |= Opcodes.ACC_PUBLIC; else if ((ac & Opcodes.ACC_STATIC) == 0) ac |= Opcodes.ACC_FINAL; }
                return new MethodVisitor(API, super.visitMethod(ac, nm, d, s, ex)) { public void visitInvokeDynamicInsn(String m, String ds, Handle bsm, Object... g) { String c = own + "$$L" + n[0]++; try { put(c + ".class", make(c, m, ds, bsm, g, own)); } catch (IOException e) { throw new RuntimeException(e); } made++; super.visitMethodInsn(Opcodes.INVOKESTATIC, c, "make", ds, false); } };
            }
        }, 0);
        return w.toByteArray();
    }
    static byte[] make(String c, String sam, String ds, Handle bsm, Object[] g, String own) {
        Type[] cap = Type.getArgumentTypes(ds); String iface = Type.getReturnType(ds).getInternalName(); List<String> ifs = new ArrayList<>(List.of(iface)); Set<String> bridges = new LinkedHashSet<>(); Type erased = (Type) g[0], inst = (Type) g[2]; Handle h = (Handle) g[1]; bridges.add(erased.getDescriptor());
        if (bsm.getName().equals("altMetafactory")) { int f = (Integer) g[3], i = 4; if ((f & 2) != 0) { int k = (Integer) g[i++]; while (k-- > 0) ifs.add(((Type) g[i++]).getInternalName()); } if ((f & 4) != 0) { int k = (Integer) g[i++]; while (k-- > 0) bridges.add(((Type) g[i++]).getDescriptor()); } }
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS); w.visit(Opcodes.V1_8 - 2, Opcodes.ACC_FINAL | Opcodes.ACC_SUPER | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_PUBLIC, c, null, "java/lang/Object", ifs.toArray(new String[0]));
        for (int i = 0; i < cap.length; i++) w.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "a" + i, cap[i].getDescriptor(), null, null).visitEnd();
        String init = Type.getMethodDescriptor(Type.VOID_TYPE, cap); MethodVisitor m = w.visitMethod(Opcodes.ACC_PRIVATE, "<init>", init, null, null); m.visitCode(); m.visitVarInsn(Opcodes.ALOAD, 0); m.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false); int v = 1; for (int i = 0; i < cap.length; i++) { m.visitVarInsn(Opcodes.ALOAD, 0); m.visitVarInsn(cap[i].getOpcode(Opcodes.ILOAD), v); v += cap[i].getSize(); m.visitFieldInsn(Opcodes.PUTFIELD, c, "a" + i, cap[i].getDescriptor()); } m.visitInsn(Opcodes.RETURN); m.visitMaxs(0, 0); m.visitEnd();
        m = w.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "make", ds, null, null); m.visitCode(); m.visitTypeInsn(Opcodes.NEW, c); m.visitInsn(Opcodes.DUP); v = 0; for (Type t : cap) { m.visitVarInsn(t.getOpcode(Opcodes.ILOAD), v); v += t.getSize(); } m.visitMethodInsn(Opcodes.INVOKESPECIAL, c, "<init>", init, false); m.visitInsn(Opcodes.ARETURN); m.visitMaxs(0, 0); m.visitEnd();
        for (String d : bridges) {
            m = w.visitMethod(Opcodes.ACC_PUBLIC, sam, d, null, null); m.visitCode(); int tag = h.getTag(); Type[] want; { List<Type> l = new ArrayList<>(); if (tag != Opcodes.H_INVOKESTATIC && tag != Opcodes.H_NEWINVOKESPECIAL) l.add(Type.getObjectType(h.getOwner())); l.addAll(Arrays.asList(Type.getArgumentTypes(h.getDesc()))); want = l.toArray(new Type[0]); }
            if (tag == Opcodes.H_NEWINVOKESPECIAL) { m.visitTypeInsn(Opcodes.NEW, h.getOwner()); m.visitInsn(Opcodes.DUP); }
            int k = 0; for (int i = 0; i < cap.length; i++) { m.visitVarInsn(Opcodes.ALOAD, 0); m.visitFieldInsn(Opcodes.GETFIELD, c, "a" + i, cap[i].getDescriptor()); k++; }
            Type[] from = Type.getArgumentTypes(d), mid = inst.getArgumentTypes(); v = 1; for (int i = 0; i < from.length; i++) { m.visitVarInsn(from[i].getOpcode(Opcodes.ILOAD), v); v += from[i].getSize(); adapt(m, from[i], mid[i]); adapt(m, mid[i], want[k++]); }
            int op = tag == Opcodes.H_INVOKESTATIC ? Opcodes.INVOKESTATIC : tag == Opcodes.H_INVOKEINTERFACE ? Opcodes.INVOKEINTERFACE : tag == Opcodes.H_NEWINVOKESPECIAL ? Opcodes.INVOKESPECIAL : h.isInterface() ? Opcodes.INVOKEINTERFACE : Opcodes.INVOKEVIRTUAL; if (tag == Opcodes.H_INVOKESPECIAL && !h.getName().startsWith("lambda$")) throw new RuntimeException("super method reference in " + own);
            m.visitMethodInsn(op, h.getOwner(), h.getName(), h.getDesc(), h.isInterface()); Type got = tag == Opcodes.H_NEWINVOKESPECIAL ? Type.getObjectType(h.getOwner()) : Type.getReturnType(h.getDesc()), need = Type.getReturnType(d);
            if (need.getSort() == Type.VOID) { if (got.getSize() == 2) m.visitInsn(Opcodes.POP2); else if (got.getSize() == 1) m.visitInsn(Opcodes.POP); m.visitInsn(Opcodes.RETURN); } else { adapt(m, got, need); m.visitInsn(need.getOpcode(Opcodes.IRETURN)); }
            m.visitMaxs(0, 0); m.visitEnd();
        }
        w.visitEnd(); return w.toByteArray();
    }
    static final String[] BOX = {null, "java/lang/Boolean", "java/lang/Character", "java/lang/Byte", "java/lang/Short", "java/lang/Integer", "java/lang/Float", "java/lang/Long", "java/lang/Double"}; static final String[] UN = {null, "booleanValue", "charValue", "byteValue", "shortValue", "intValue", "floatValue", "longValue", "doubleValue"};
    static boolean prim(Type t) { return t.getSort() < Type.ARRAY; }
    static void adapt(MethodVisitor m, Type a, Type b) {
        if (a.equals(b)) return; if (prim(a) && !prim(b)) { m.visitMethodInsn(Opcodes.INVOKESTATIC, BOX[a.getSort()], "valueOf", "(" + a.getDescriptor() + ")L" + BOX[a.getSort()] + ";", false); return; }
        if (!prim(a) && prim(b)) { m.visitTypeInsn(Opcodes.CHECKCAST, BOX[b.getSort()]); m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BOX[b.getSort()], UN[b.getSort()], "()" + b.getDescriptor(), false); return; }
        if (prim(a)) { String s = a.getDescriptor() + b.getDescriptor(); switch (s) { case "IF": m.visitInsn(Opcodes.I2F); return; case "IJ": m.visitInsn(Opcodes.I2L); return; case "ID": m.visitInsn(Opcodes.I2D); return; case "FD": m.visitInsn(Opcodes.F2D); return; default: if ("BSCI".indexOf(a.getDescriptor()) >= 0 && b.getDescriptor().equals("I")) return; throw new RuntimeException("convert " + s); } }
        if (!b.getInternalName().equals("java/lang/Object")) m.visitTypeInsn(Opcodes.CHECKCAST, b.getInternalName());
    }
}
