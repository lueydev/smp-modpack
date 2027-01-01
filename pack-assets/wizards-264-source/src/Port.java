import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static org.objectweb.asm.Opcodes.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Port {
 static final String MC="net/minecraft/", POI=MC+"world/entity/ai/village/poi/PoiTypes", POID="(Lnet/minecraft/resources/ResourceKey;Ljava/util/Set;II)Lnet/minecraft/core/Holder;";
 static final String SLOT=MC+"world/inventory/Slot", SECTION=SLOT+"$Section", ARG="Lcom/mojang/brigadier/arguments/ArgumentType;";
 static int changes;
 static void migrate(ClassNode c,MethodNode m){
  int slots=0;
  var ins=m.instructions;
  for(var x:ins.toArray()){
   if(x instanceof FieldInsnNode f){
    if(f.owner.equals(MC+"tags/EntityTypeTags")&&f.name.equals("FREEZE_IMMUNE_ENTITY_TYPES")){f.name="IMMUNE_TO_FREEZING";changes++;}
    if(f.owner.equals(MC+"commands/Commands")&&f.name.equals("LEVEL_GAMEMASTERS")){f.owner=MC+"commands/CommandPermissionLevels";changes++;}
    if(f.owner.equals(MC+"sounds/SoundEvents")&&Set.of("SHIELD_BLOCK","SHIELD_BREAK").contains(f.name)){f.desc="Lnet/minecraft/core/Holder;";changes++;}
   }
   if(!(x instanceof MethodInsnNode a))continue;
   if(a.owner.equals(MC+"util/Mth")&&a.name.equals("clamp")){
    // 26.3 uses min(max(value,min),max), including inverted bounds.
    String t=a.desc.substring(1,2);
    if(!Set.of("I","F","D").contains(t))throw new IllegalStateException(a.desc);
    int tmp=m.maxLocals; m.maxLocals+=t.equals("D")?2:1;
    int store=switch(t){case "I"->ISTORE;case "D"->DSTORE;default->FSTORE;};
    ins.insertBefore(a,new VarInsnNode(store,tmp));
    ins.insertBefore(a,new MethodInsnNode(INVOKESTATIC,"java/lang/Math","max","("+t+t+")"+t,false));
    ins.insertBefore(a,new VarInsnNode(store-ISTORE+ILOAD,tmp));
    a.owner="java/lang/Math";a.name="min";a.desc="("+t+t+")"+t;changes++;
   }
   if(a.owner.equals(MC+"commands/arguments/EntityArgument")&&Set.of("player","players").contains(a.name)){
    a.desc="()"+ARG;changes++;
   }
   if(a.owner.equals(MC+"commands/arguments/ResourceArgument")&&a.name.equals("resource")){
    ins.insertBefore(a,new InsnNode(SWAP));ins.insertBefore(a,new InsnNode(POP));
    a.desc="(Lnet/minecraft/resources/ResourceKey;)"+ARG;changes++;
   }
   if(a.owner.equals(SLOT)&&a.name.equals("<init>")&&a.desc.equals("(Lnet/minecraft/world/Container;III)V")){
    if(c.name.endsWith("/WrappedSlot")){
     ins.insertBefore(a,new VarInsnNode(ALOAD,1));
     ins.insertBefore(a,new MethodInsnNode(INVOKEVIRTUAL,SLOT,"getSection","()L"+SECTION+";",false));
    }else{
     String sec=switch(c.name.substring(c.name.lastIndexOf('/')+1)){
      case "SpellBindingScreenHandler" -> slots++==0?"INVENTORY":"HOTBAR";
      case "SpellBindingScreenHandler$2" -> "INPUT";
      case "SpellBindingScreenHandler$3" -> "SECOND_INPUT";
      case "SpellChoiceScreenHandler$ReadOnlySlot" -> "CONTAINER";
      default -> throw new IllegalStateException(c.name);
     };
     ins.insertBefore(a,new FieldInsnNode(GETSTATIC,SECTION,sec,"L"+SECTION+";"));
    }
    a.desc="(Lnet/minecraft/world/Container;IIIL"+SECTION+";)V";changes++;
   }
   if(a.owner.endsWith("/poi/PoiHelper")&&a.name.equals("register")){
    // The caller supplies the same Set, ticket count and search distance as in 26.3.
    int i=m.maxLocals; m.maxLocals+=3;
    ins.insertBefore(a,new VarInsnNode(ASTORE,i));ins.insertBefore(a,new VarInsnNode(ISTORE,i+1));ins.insertBefore(a,new VarInsnNode(ISTORE,i+2));
    ins.insertBefore(a,new FieldInsnNode(GETSTATIC,MC+"core/registries/Registries","POINT_OF_INTEREST_TYPE","Lnet/minecraft/resources/ResourceKey;"));
    ins.insertBefore(a,new InsnNode(SWAP));
    ins.insertBefore(a,new MethodInsnNode(INVOKESTATIC,MC+"resources/ResourceKey","create","(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/resources/ResourceKey;",false));
    ins.insertBefore(a,new VarInsnNode(ALOAD,i));ins.insertBefore(a,new VarInsnNode(ILOAD,i+2));ins.insertBefore(a,new VarInsnNode(ILOAD,i+1));
    if(a.getNext().getOpcode()!=POP)throw new IllegalStateException("POI result");
    a.owner=POI;a.desc=POID;changes++;
   }
  }
 }
 static byte[] patch(byte[] bytes){
  var c=new ClassNode(); new ClassReader(bytes).accept(c,0);int before=changes;
  if(c.name.endsWith("/SpellBindRandomlyLootFunction")){
   String loot=MC+"world/level/storage/loot/";
   var v=c.visitMethod(ACC_PUBLIC,"validateCustom","(L"+loot+"ValidationContext;)V",null,null);
   v.visitCode();
   for(String key:List.of("tier","count")){
    v.visitVarInsn(ALOAD,1);v.visitLdcInsn(key);v.visitVarInsn(ALOAD,0);
    v.visitFieldInsn(GETFIELD,c.name,key,"Lnet/minecraft/core/Holder;");
    v.visitMethodInsn(INVOKESTATIC,loot+"Validatable","validateHolder","(L"+loot+"ValidationContext;Ljava/lang/String;Lnet/minecraft/core/Holder;)V",true);
   }
   v.visitInsn(RETURN); v.visitMaxs(0,0);v.visitEnd();changes++;
  }
  for(var m:c.methods)migrate(c,m);
  c=Client.adapt(c);
  if(changes==before)return bytes;
  var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);return w.toByteArray();
 }
 static void add(ZipOutputStream out,String name,byte[] bytes)throws IOException{
  var ent=new ZipEntry(name); ent.setTime(1262304000000L);out.putNextEntry(ent);out.write(bytes);out.closeEntry();
 }
 public static void main(String[] args)throws Exception{
  Files.createDirectories(Path.of("build"));
  for(String file:args){
   changes=0;
   Path from=Path.of(file);String name=from.getFileName().toString();
   boolean wiz=name.startsWith("wizards-");
   Path to=Path.of("build",name.replace(".jar","-nouc264-dev.jar"));
   try(var z=new ZipFile(from.toFile());var out=new ZipOutputStream(Files.newOutputStream(to))){
    for(var e:Collections.list(z.entries())){
     if(e.isDirectory())continue;
     String path=e.getName();byte[] data=z.getInputStream(e).readAllBytes();
     if(path.endsWith(".class")) data=patch(data);
     if(path.startsWith("META-INF/jars/bundle-api-")&&path.endsWith(".jar")){
      var buffer=new ByteArrayOutputStream();
      try(var zin=new ZipInputStream(new ByteArrayInputStream(data));var zout=new ZipOutputStream(buffer)){
       for(ZipEntry ne;(ne=zin.getNextEntry())!=null;){
        if(ne.isDirectory())continue;var body=zin.readAllBytes();
        add(zout,ne.getName(),ne.getName().endsWith(".class")?patch(body):body);
       }
      }
      data=buffer.toByteArray();
     }
     if(path.equals("fabric.mod.json")){
      var meta=JsonParser.parseString(new String(data,UTF_8)).getAsJsonObject();
      meta.addProperty("version",meta.get("version").getAsString().split("\\+")[0]+"+26.4.nouc.dev1");
      meta.getAsJsonObject("depends").addProperty("minecraft","26.4");
      if(wiz)meta.addProperty("accessWidener","nouc-wizards.accesswidener");
      data=meta.toString().getBytes(UTF_8);
     }
     add(out,path,data);
    }
    if(name.startsWith("spell_engine-")){
     try(var files=Files.list(Path.of("build/nouc/wizards"))){
      for(Path f:files.sorted().toList())if(f.getFileName().toString().startsWith("Graphics264"))add(out,"nouc/wizards/"+f.getFileName(),Files.readAllBytes(f));
     }
    }
    if(wiz)add(out,"nouc-wizards.accesswidener",("accessWidener v2 official\naccessible method "+POI+" register "+POID+"\n").getBytes(UTF_8));
   }
   System.out.println(name+" edits="+changes);
  }
 }
}





