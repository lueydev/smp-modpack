import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.commons.*;
import java.util.*;
import static org.objectweb.asm.Opcodes.*;

final class Client {
 static final String GUI="net/minecraft/client/gui/", G=GUI+"GuiGraphicsExtractor", RG="net/minecraft/core/Registry", WR="net/minecraft/core/WritableRegistry", ID="Lnet/minecraft/resources/Identifier;";
 static final String R="net/minecraft/client/renderer/", RP=R+"RenderPipelines", OLD="com/mojang/renderpearl/api/pipeline/RenderPipeline", NEW="com/mojang/blaze3d/pipeline/RenderPipeline", LEVEL="net/fabricmc/fabric/api/client/rendering/v1/level/";
 static final String OIT=R+"oit/OitPipelineSet", BR="nouc/wizards/Graphics264";
 static final Map<String,String> types=Map.of(LEVEL+"LevelRenderContext",LEVEL+"LevelSubmitContext",OLD,NEW,OLD+"$Builder",NEW+"$Builder",OLD+"$Snippet",NEW+"$Snippet","com/mojang/renderpearl/api/vertex/VertexFormat","com/mojang/blaze3d/vertex/VertexFormat",OIT,BR+"$Stages",OIT+"$Builder",BR+"$StagesBuilder");
 static ClassNode adapt(ClassNode c){
  boolean numeric=c.name.endsWith("/NumericPropertiesMixin");
  if(numeric)c.fields.removeIf(f->f.name.equals("ID_MAPPER"));
  for(var m:new ArrayList<>(c.methods)){
   var ins=m.instructions;
   if(c.name.equals("net/spell_engine/fabric/client/FabricClientMod")){
    String hud="(L"+G+";)V";
    if(m.name.equals("lambda$onInitializeClient$1")&&m.desc.endsWith("/DeltaTracker;)V")){
     m.desc=hud;m.localVariables=null;m.parameters=null;
     InsnList tracker=new InsnList();tracker.add(new VarInsnNode(ALOAD,0));
     tracker.add(new MethodInsnNode(INVOKEVIRTUAL,G,"deltaTracker","()Lnet/minecraft/client/DeltaTracker;",false));
     tracker.add(new VarInsnNode(ASTORE,1));ins.insert(tracker);Port.changes++;
    }
    for(var node:ins.toArray())if(node instanceof InvokeDynamicInsnNode dyn&&dyn.desc.endsWith("/HudElement;")){
     var original=(Handle)dyn.bsmArgs[1];
     dyn.bsmArgs[0]=dyn.bsmArgs[2]=Type.getMethodType(hud);
     dyn.bsmArgs[1]=new Handle(original.getTag(),original.getOwner(),original.getName(),hud,original.isInterface());Port.changes++;
    }
   }
   if(numeric&&m.name.equals("bundleapi$bootstrap")){
    m.desc="(L"+WR+";"+m.desc.substring(1);m.localVariables=null;m.parameters=null;
    for(var x:ins.toArray()){
     if(x instanceof FieldInsnNode f&&f.name.equals("ID_MAPPER"))ins.set(x,new VarInsnNode(ALOAD,0));
     if(x instanceof MethodInsnNode a&&a.name.equals("put"))ins.set(x,new MethodInsnNode(INVOKESTATIC,RG,"register","(L"+WR+";"+ID+"Ljava/lang/Object;)Ljava/lang/Object;",true));
    }
    Port.changes++;
   }
   if(m.name.startsWith("extract")&&Set.of("extractWidgetRenderState","extractContents","extractRenderState","extractBackground","extractLabels").contains(m.name)&&
        (m.desc.equals("(L"+G+";IIF)V")||m.desc.equals("(L"+G+";II)V"))){
    String desc="(L"+G+";)V";
    if(c.methods.stream().noneMatch(o->o.name.equals(m.name)&&o.desc.equals(desc))){
     var b=c.visitMethod(ACC_PUBLIC,m.name,desc,null,null);
     b.visitCode();b.visitVarInsn(ALOAD,0);b.visitVarInsn(ALOAD,1);
     for(String key:List.of("mouseX","mouseY","partialTicks")){
      if(key.equals("partialTicks")&&!m.desc.endsWith("F)V"))break;
      b.visitVarInsn(ALOAD,1);b.visitMethodInsn(INVOKEVIRTUAL,G,key,key.equals("partialTicks")?"()F":"()I",false);
     }
     b.visitMethodInsn(INVOKEVIRTUAL,c.name,m.name,m.desc,false);b.visitInsn(RETURN);b.visitMaxs(0,0);b.visitEnd();Port.changes++;
    }
   }
   for(var x:ins.toArray()){
    if(x instanceof FieldInsnNode f&&f.owner.equals(RP)){
     if(f.name.equals("GUI")||f.name.equals("GUI_TEXTURED")){
      f.owner=GUI+"GuiPipeline";f.name=f.name.equals("GUI")?"DEFAULT":"TEXTURED";f.desc="L"+f.owner+";";
     }else f.owner=f.name.equals("GLOBALS_SNIPPET")?R+"pipeline/RenderPipelines":BR;
     Port.changes++;
    }
    if(!(x instanceof MethodInsnNode a))continue;
    if(a.owner.equals(R+"texture/DynamicTexture")&&a.name.equals("<init>")){
     var start=a.getPrevious();
     while(start!=null&&start.getOpcode()!=Opcodes.NEW)start=start.getPrevious();
     if(!(start instanceof TypeInsnNode n)||!n.desc.equals(a.owner))throw new IllegalStateException("dynamic texture");
     n.desc=R+"texture/ExternalTextureProvider";
     ins.insertBefore(a,new MethodInsnNode(INVOKESTATIC,R+"texture/TextureResources","from2dImage",a.desc.replace(")V",")L"+R+"texture/TextureResources;"),false));
     a.owner=n.desc;a.desc="(L"+R+"texture/TextureResources;)V";Port.changes++;
    }
    if(a.owner.equals(R+"texture/TextureManager")&&a.name.equals("register")){
     a.name="registerProvider";a.desc=a.desc.replace("/AbstractTexture;","/TextureProvider;");Port.changes++;
    }
    if(a.owner.equals(G)&&a.desc.contains("L"+OLD+";")){
     a.desc=a.desc.replace("L"+OLD+";","L"+GUI+"GuiPipeline;");Port.changes++;
    }
    if(a.owner.startsWith(GUI+"screens/")&&a.name.startsWith("extract")&&a.desc.equals("(L"+G+";IIF)V")){
     ins.insertBefore(a,new InsnNode(POP));ins.insertBefore(a,new InsnNode(POP2));a.desc="(L"+G+";)V";Port.changes++;
    }
    if(a.owner.endsWith("/CyclingSlotBackground")&&a.name.equals("extractRenderState")&&a.desc.contains(";FII")){
     int tmp=m.maxLocals;m.maxLocals+=2;
     ins.insertBefore(a,new VarInsnNode(ISTORE,tmp));ins.insertBefore(a,new VarInsnNode(ISTORE,tmp+1));
     ins.insertBefore(a,new InsnNode(POP));ins.insertBefore(a,new VarInsnNode(ILOAD,tmp+1));ins.insertBefore(a,new VarInsnNode(ILOAD,tmp));
     a.desc=a.desc.replace(";FII",";II");Port.changes++;
    }
    if(a.name.equals("register")&&Set.of("net/fabricmc/fabric/api/client/rendering/v1/EntityRendererRegistry",GUI+"screens/MenuScreens",R+"blockentity/BlockEntityRenderers").contains(a.owner)){
     boolean menu=a.owner.endsWith("/MenuScreens"),block=a.owner.endsWith("/BlockEntityRenderers");
     String origin=menu?"MENU":block?"BLOCK_ENTITY_TYPE":"ENTITY_TYPE",dest=menu?"MENU_SCREEN":block?"BLOCK_ENTITY_RENDERER":"ENTITY_RENDERER";
     int tmp=m.maxLocals++;
     ins.insertBefore(a,new VarInsnNode(ASTORE,tmp));
     ins.insertBefore(a,new FieldInsnNode(GETSTATIC,"net/minecraft/core/registries/BuiltInRegistries",origin,origin.equals("ENTITY_TYPE")?"Lnet/minecraft/core/DefaultedRegistry;":"L"+RG+";"));
     ins.insertBefore(a,new InsnNode(SWAP));
     ins.insertBefore(a,new MethodInsnNode(INVOKEINTERFACE,RG,"getKey","(Ljava/lang/Object;)"+ID,true));
     ins.insertBefore(a,new FieldInsnNode(GETSTATIC,"net/minecraft/client/core/registries/BuiltInClientRegistries",dest,"L"+RG+";"));
     ins.insertBefore(a,new InsnNode(SWAP));ins.insertBefore(a,new VarInsnNode(ALOAD,tmp));
     ins.insert(a,new InsnNode(POP));
     ins.set(a,new MethodInsnNode(INVOKESTATIC,RG,"register","(L"+RG+";"+ID+"Ljava/lang/Object;)Ljava/lang/Object;",true));Port.changes++;
    }
    if(a.owner.equals(R+"rendertype/RenderSetup")&&a.name.equals("builder")&&a.desc.contains(OLD)){a.owner=BR;Port.changes++;}
    if(a.name.equals("setOitPipelines")&&a.owner.endsWith("/RenderSetup$RenderSetupBuilder")){
     a.desc="(L"+a.owner+";"+a.desc.substring(1);a.owner=BR;a.setOpcode(INVOKESTATIC);Port.changes++;
    }
   }
  }
  var out=new ClassNode();
  c.accept(new ClassRemapper(out,new Remapper(ASM9){
   @Override public String map(String s){String v=types.get(s);if(v!=null){Port.changes++;return v;}return s;}
  }));
  return out;
 }
}




