// Local adapter for AshVehicle 4.6.1 and SBW 0.8.9.2-hotfix. Never overwrite source.
import java.util.zip.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;
public class AshCompat {
    static final String owner="Aru/Aru/ashvehicle/mixin/VehicleEntityMixin";
    static int changes;
    static byte[] adapt(byte[] data) {
        ClassReader reader=new ClassReader(data);
        ClassWriter out=new ClassWriter(0);
        reader.accept(new ClassVisitor(Opcodes.ASM9,out) {
            String rename(String name,String desc) {
                if (name.equals("getOBB") && desc.equals("()Ljava/util/List;")) {changes++;return "getObb";}
                return name;
            }
            @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] ex) {
                return new MethodVisitor(Opcodes.ASM9,super.visitMethod(access,rename(name,desc),desc,sig,ex)) {
                    @Override public void visitMethodInsn(int op,String target,String method,String descriptor,boolean itf) {
                        super.visitMethodInsn(op,target,target.equals(owner)?rename(method,descriptor):method,descriptor,itf);
                    }
                };
            }
        },0);
        if(changes!=2) throw new IllegalStateException("Unexpected SBW hook");
        return out.toByteArray();
    }
    public static void main(String[] args)throws Exception {
        Path input=Path.of(args[0]);
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(input)));
        if(!digest.equals("9771e1edd5a990b120909dec3cf5b8d8c281215f987c1d6e3326b9ff70969caf")) throw new IllegalArgumentException("Unrecognized archive");
        try(var in=new ZipFile(input.toFile());var out=new ZipOutputStream(Files.newOutputStream(Path.of(args[1]),StandardOpenOption.CREATE_NEW))) {
            var it=in.entries();
            while(it.hasMoreElements()) {
                var e=it.nextElement();
                String name=e.getName();
                if (name.equals("assets/ashvehicle/textures/item/ashvehicle-tank-item.png"))continue; // invalid JPEG in atlas
                byte[] data=in.getInputStream(e).readAllBytes();
                if(name.equals(owner+".class"))data=adapt(data);
                if(name.equals("data/ashvehicle/sbw/vehicles/uh-60.json"))name=name.replace("uh-60","uh_60");
                if(name.equals("assets/ashvehicle/models/item/ashvehicle-tank-item.json"))
                    data="{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"minecraft:item/minecart\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                var next=new ZipEntry(name);next.setTime(e.getTime());
                out.putNextEntry(next);out.write(data);out.closeEntry();
            }
        }
    }
}
