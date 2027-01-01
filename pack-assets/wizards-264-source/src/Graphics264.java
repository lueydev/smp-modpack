package nouc.wizards;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderSetup.RenderSetupBuilder;
import java.util.*;
import java.util.function.*;

public final class Graphics264 {
 private static RenderPipeline.Builder matrices(){
  return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
    .withBindGroupLayout(BindGroupLayouts.FOG);
 }
 private static RenderPipeline.Builder entity(){
  return matrices().withVertexShader("core/entity").withFragmentShader("core/entity")
   .withVertexBinding(0,DefaultVertexFormat.ENTITY).withPrimitiveTopology(PrimitiveTopology.QUADS)
   .withBindGroupLayout(BindGroupLayouts.SAMPLER0).withBindGroupLayout(BindGroupLayouts.LIGHTING)
   .withDepthStencilState(DepthStencilState.DEFAULT);
 }
 public static final RenderPipeline.Snippet ENTITY_SNIPPET=entity().withBindGroupLayout(BindGroupLayouts.SAMPLER2).buildSnippet();
 public static final RenderPipeline.Snippet ENTITY_EMISSIVE_SNIPPET=entity().withShaderDefine("EMISSIVE").buildSnippet();
 public static final RenderPipeline.Snippet OIT_ENTITY_SNIPPET=entity().buildSnippet();
 public static final RenderPipeline.Snippet BEACON_BEAM_SNIPPET=matrices().withVertexShader("core/rendertype_beacon_beam").withFragmentShader("core/rendertype_beacon_beam")
  .withBindGroupLayout(BindGroupLayouts.SAMPLER0).withVertexBinding(0,DefaultVertexFormat.BLOCK)
  .withPrimitiveTopology(PrimitiveTopology.QUADS).withDepthStencilState(DepthStencilState.DEFAULT).buildSnippet();
 public static final class Stages {
  private final Function<OitStage,RenderPipeline> lookup;
  Stages(Function<OitStage,RenderPipeline> fn){lookup=fn;}
  public static StagesBuilder builder(String name,RenderPipeline.Builder builder){return new StagesBuilder(name,builder.buildSnippet());}
 }
 public static final class StagesBuilder {
  final String name;
  final RenderPipeline.Snippet template;
  Consumer<RenderPipeline.Builder> accumulate=b->{};
  StagesBuilder(String name,RenderPipeline.Snippet template){this.name=name;this.template=template;}
  public StagesBuilder withAccumulateModifier(Consumer<RenderPipeline.Builder> fn){accumulate=fn;return this;}
  public Stages build(){
   var parts=new EnumMap<OitStage,RenderPipeline>(OitStage.class);
   for(var stage:OitStage.values()){
    var b=RenderPipeline.builder(template);
    b.withSnippet(switch(stage){
     case DEPTH_BOUNDS->RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
     case TRANSMITTANCE->RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
     case ACCUMULATE->RenderPipelines.OIT_ACCUMULATE_SNIPPET;
    });
    if(stage==OitStage.ACCUMULATE)accumulate.accept(b);
    parts.put(stage,b.withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath("spell_engine","pipeline/"+name+"_"+stage.name().toLowerCase(Locale.ROOT))).build());
   }
   return new Stages(parts::get);
  }
 }
 private static Stages entityStages(EntityRenderPipelineVariant v){
  return new Stages(stage->RenderPipelines.entity(new RenderPipelines.EntityParameters(v,stage)));
 }
 public static final Stages OIT_ENTITY=entityStages(EntityRenderPipelineVariant.TRANSLUCENT),
  OIT_ENTITY_CULL=entityStages(EntityRenderPipelineVariant.TRANSLUCENT_CULL),
  OIT_ENTITY_EMISSIVE=entityStages(EntityRenderPipelineVariant.TRANSLUCENT_EMISSIVE),
  OIT_BEACON_BEAM=new Stages(stage->RenderPipelines.beaconBeam(new RenderPipelines.BeaconBeamParameters(true,stage))),
  OIT_LIGHTNING=new Stages(stage->RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS,stage)));
 public static final RenderPipeline ENTITY_TRANSLUCENT=OIT_ENTITY.lookup.apply(null),
  ENTITY_TRANSLUCENT_CULL=OIT_ENTITY_CULL.lookup.apply(null),
  ENTITY_TRANSLUCENT_EMISSIVE=OIT_ENTITY_EMISSIVE.lookup.apply(null),
  LIGHTNING=OIT_LIGHTNING.lookup.apply(null),
  BEACON_BEAM_OPAQUE=RenderPipelines.beaconBeam(new RenderPipelines.BeaconBeamParameters(false,null));
 private static final Map<RenderSetupBuilder,Stages[]> waiting=Collections.synchronizedMap(new WeakHashMap<>());
 public static RenderSetupBuilder builder(RenderPipeline base){
  Stages[] oit=new Stages[1];
  var b=RenderSetup.builder(stage->stage==null||oit[0]==null?base:oit[0].lookup.apply(stage));
  waiting.put(b,oit);return b;
 }
 public static RenderSetupBuilder setOitPipelines(RenderSetupBuilder b,Stages phases){
  Objects.requireNonNull(waiting.remove(b))[0]=phases;return b;
 }
}

