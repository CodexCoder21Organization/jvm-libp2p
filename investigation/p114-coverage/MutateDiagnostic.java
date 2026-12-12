import java.nio.file.Files;
import java.nio.file.Path;
import org.jetbrains.org.objectweb.asm.*;
public final class MutateDiagnostic {
 public static void main(String[] args) throws Exception {
  String mode=args[0];
  ClassReader reader=new ClassReader(Files.readAllBytes(Path.of(args[1])));
  ClassWriter writer=new ClassWriter(0);
  reader.accept(new ClassVisitor(Opcodes.ASM9,writer) {
   @Override public void visitEnd() {
    MethodVisitor mv=super.visitMethod(Opcodes.ACC_PUBLIC,"exceptionCaught","(Lio/netty/channel/ChannelHandlerContext;Ljava/lang/Throwable;)V",null,null);
    mv.visitCode(); Label ordinary=new Label();
    mv.visitVarInsn(Opcodes.ALOAD,2); mv.visitTypeInsn(Opcodes.INSTANCEOF,"java/io/IOException"); mv.visitJumpInsn(Opcodes.IFEQ,ordinary);
    if (mode.equals("silent")) mv.visitInsn(Opcodes.RETURN);
    else { mv.visitVarInsn(Opcodes.ALOAD,2); mv.visitInsn(Opcodes.ICONST_0); mv.visitTypeInsn(Opcodes.ANEWARRAY,"java/lang/StackTraceElement"); mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL,"java/lang/Throwable","setStackTrace","([Ljava/lang/StackTraceElement;)V",false); }
    mv.visitLabel(ordinary); mv.visitFrame(Opcodes.F_SAME,0,null,0,null);
    mv.visitVarInsn(Opcodes.ALOAD,0); mv.visitVarInsn(Opcodes.ALOAD,1); mv.visitVarInsn(Opcodes.ALOAD,2);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL,"io/libp2p/mux/MuxHandler","exceptionCaught","(Lio/netty/channel/ChannelHandlerContext;Ljava/lang/Throwable;)V",false);
    mv.visitInsn(Opcodes.RETURN); mv.visitMaxs(3,3); mv.visitEnd(); super.visitEnd();
   }
  },0);
  Path output=Path.of(args[2]); Files.createDirectories(output.getParent()); Files.write(output,writer.toByteArray());
 }
}
