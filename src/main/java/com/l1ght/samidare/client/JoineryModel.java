package com.l1ght.samidare.client;

import com.google.common.cache.*;
import com.l1ght.samidare.client.sra.RenderBudget;
import com.l1ght.samidare.home.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import net.neoforged.neoforge.model.data.*;
import static com.l1ght.samidare.home.Joinery.*;
import static com.l1ght.samidare.home.LinePorts.*;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
import static com.l1ght.samidare.client.model.Quad261.*;

/** Terrain-only joinery. Once per mesh, never per frame. Masks are not registered block states. */
final class JoineryModel extends SceneDecorator<SceneModel> {
    private static final Set<String> OLD = Set.of("pendant_lamp_bar","retaining_wall_stone","konbini_freezer");
    private static final ModelProperty<Layout> JOINTS = new ModelProperty<>();
    private static final List<String> PARTS = parts();
    private static List<String> parts() {
        try (var source = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                JoineryModel.class.getResourceAsStream("/assets/samidare/joints.txt")), StandardCharsets.UTF_8))) {
            return source.lines().filter(s->!s.isBlank()).toList();
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    static void register(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        for(String name:PARTS)event.register(TabletopModel.model("joints/"+name));
    }
    static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        var library = new Library();
        for(String name:PARTS) {
            var model=event.getModels().get(TabletopModel.model("joints/"+name));
            if(model==null) throw new IllegalStateException("Unregistered joinery model: "+name);
            library.tiles.put(new Tile(name,0), List.copyOf(model.getQuads(null,null,RandomSource.create(0),ModelData.EMPTY,null)));
        }
        event.getModels().replaceAll((key,model)->{
            String id=key.id().getPath();
            if(!key.id().getNamespace().equals("samidare") || key.variant().equals("inventory") || !(managed(id)||OLD.contains(id)))return model;
            return new JoineryModel(model,library,id);
        });
    }
    private record Layout(int mask,BlockState left,BlockState right) {}
    private record Key(BlockState state,Layout layout,Direction side,RenderType type) {}
    private record Tile(String name,int turns) {}
    private static final class Library {
        final Map<Tile,List<BakedQuad>> tiles=new ConcurrentHashMap<>();
        final Cache<Key,List<BakedQuad>> cache=CacheBuilder.newBuilder().maximumWeight(RenderBudget.MASONRY_FACES)
                .weigher((Key k,List<BakedQuad> v)->Math.max(4,v.size())).build();
        final Map<End,List<Bounds>> ends=new ConcurrentHashMap<>();
        List<BakedQuad> tile(String name,int turns) {
            return tiles.computeIfAbsent(new Tile(name,turns&3),key -> Objects.requireNonNull(tiles.get(new Tile(name,0)),name)
                    .stream().map(q->TabletopModel.rotatePreview(q,key.turns)).toList());
        }
    }
    private final Library library;
    private final String name;
    private JoineryModel(SceneModel base,Library parts,String id){super(base);library=parts;name=id;}
    @Override public ModelData getModelData(BlockAndTintGetter world,BlockPos pos,BlockState s,ModelData incoming) {
        var data=super.getModelData(world,pos,s,incoming);
        if(!s.hasProperty(FACING))return data;
        var f=s.getValue(FACING);
        int mask=layout(world,pos,s);
        if (name.equals(Escalator.RUN) && s.getValue(Escalator.TRAVEL)!=Escalator.Travel.STOPPED) {
            EscalatorMotion.observe(pos);
            mask |= SPECIAL;
        }
        // A mating frame (including a supported corner) owns the shared leg. Never remove
        // end fittings for the implicit axis of a lone piece or a Create belt.
        if (path(name) && (mask&15)==SIDES) {
            var d = f.getAxis()==Direction.Axis.Z ? Direction.WEST : Direction.NORTH;
            var q = pos.relative(d);
            var n = world.getBlockState(q);
            if (n.is(s.getBlock()) && n.getValue(FACING).getAxis()==f.getAxis())
                mask |= d==f.getClockWise()?UP:DOWN;
        }
        if (name.equals(ROLLER) && RollerCargo.drive != null && ((HomeBlock)s.getBlock()).mode(s) == 1)
            RollerMotion.observe(pos);
        if(OLD.contains(name)) {
            // These older assets face NORTH in their source JSON. No state conversion on disk.
            f=f.getOpposite();
            if(world.getBlockState(pos.relative(f.getClockWise())).is(s.getBlock()) && world.getBlockState(pos.relative(f.getClockWise())).getValue(FACING)==s.getValue(FACING))mask|=LEFT;
            if(world.getBlockState(pos.relative(f.getCounterClockWise())).is(s.getBlock()) && world.getBlockState(pos.relative(f.getCounterClockWise())).getValue(FACING)==s.getValue(FACING))mask|=RIGHT;
        }
        if(mask==0 && !name.equals("district_queue_post") && !name.equals("district_cove_light") && !name.equals("district_maintenance_rail"))return data;
        boolean edges=!shaped(name) && !name.equals("district_glass_arcade") && !name.equals("district_skywalk_frame");
        var a=edges&&(mask&LEFT)!=0 ? world.getBlockState(pos.relative(f.getClockWise())):null;
        var b=edges&&(mask&RIGHT)!=0 ? world.getBlockState(pos.relative(f.getCounterClockWise())):null;
        return data.derive().with(JOINTS,new Layout(mask,a,b)).build();
    }
    @Override public SceneLayers getRenderTypes(BlockState s,RandomSource random,ModelData data) {
        var nativeTypes=super.getRenderTypes(s,random,data);
        return data.has(JOINTS)&&!nativeTypes.contains(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock()) ? SceneLayers.union(nativeTypes,SceneLayers.of(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())):nativeTypes;
    }
    @Override public List<BakedQuad> getQuads(BlockState s,Direction side,RandomSource random,ModelData data,RenderType type) {
        Layout layout=data.get(JOINTS);
        if(layout==null || s==null)return super.getQuads(s,side,random,data,type);
        Key key=new Key(s,layout,side,type);
        var hit=library.cache.getIfPresent(key);
        if(hit!=null)return hit;
        var base=type==null||super.getRenderTypes(s,random,data).contains(type) ? super.getQuads(s,side,random,data,type):List.<BakedQuad>of();
        if(base.isEmpty() && side!=null)return base;
        var result=assemble(key,base);
        library.cache.put(key,result);
        return result;
    }
    private record End(BlockState state,Direction normal) {}
    private record Bounds(float x,float y,float z,float X,float Y,float Z) {
        static Bounds of(BakedQuad q,int turns){
            int[] v=com.l1ght.samidare.client.model.Quad261.unpack(q);float x=99,y=99,z=99,X=-99,Y=-99,Z=-99;
            for(int i=0;i<4;i++) {
                int j=i*STRIDE+POSITION;
                float a=Float.intBitsToFloat(v[j])*16,b=Float.intBitsToFloat(v[j+1])*16,c=Float.intBitsToFloat(v[j+2])*16;
                for(int t=0;t<turns;t++){float tmp=a;a=c;c=16-tmp;}
                x=Math.min(a,x);y=Math.min(b,y);z=Math.min(c,z);X=Math.max(a,X);Y=Math.max(b,Y);Z=Math.max(c,Z);
            }
            return new Bounds(x,y,z,X,Y,Z);
        }
        boolean edge(boolean left){return left ? Math.abs(x)<.001 && Math.abs(X)<.001 : Math.abs(x-16)<.001 && Math.abs(X-16)<.001;}
        boolean covers(Bounds other){return y<=other.y+.001 && Y>=other.Y-.001 && z<=other.z+.001 && Z>=other.Z-.001;}
    }
    // A matching opaque end face is required. A neighbour with a different height, door or pose
    // may expose part of the section; never discard that whole side just because its ID matches.
    private boolean covered(BlockState neighbour,Direction d,Bounds bounds,int turns,boolean left) {
        if(neighbour==null || !bounds.edge(left))return false;
        var caps=library.ends.computeIfAbsent(new End(neighbour,d),k->{
            var model=com.l1ght.samidare.client.model.SceneBake261.block(neighbour);
            var random=RandomSource.create(0);
            var list=new ArrayList<Bounds>();
            if(!model.getRenderTypes(neighbour,random,ModelData.EMPTY).contains(net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock()))return list;
            for(int i=0;i<2;i++) for(var q:model.getQuads(neighbour,i==0?d:null,random,ModelData.EMPTY,net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())) {
                if(q.direction()!=d)continue;
                Bounds other=Bounds.of(q,turns);
                if(!other.edge(!left))continue;
                // Compare the neighbour's *assembled* end. A cap from the solo model
                // cannot hide our side after that module has given up its end post.
                if(neighbour.getBlock() instanceof HomeBlock h &&
                        remove(h.id,other,left?RIGHT:LEFT,h.cell(neighbour)))continue;
                list.add(other);
            }
            return list;
        });
        for(var c:caps)if(c.covers(bounds))return true;
        return false;
    }
    private static String counterReturn(BlockState state) {
        if (state == null || !(state.getBlock() instanceof HomeBlock b)) return null;
        return switch (b.id) {
            case "district_prep_bench" -> "counter_bench";
            case "district_scullery" -> "counter_sink";
            default -> null;
        };
    }
    private List<BakedQuad> assemble(Key key,List<BakedQuad> base) {
        BlockState state=key.state;
        int m=key.layout.mask, sides=m&15;
        Direction f=state.getValue(FACING);
        if(OLD.contains(name)) f=f.getOpposite();
        int turns=f.get2DDataValue();
        int[] cell=state.getBlock() instanceof HomeBlock h?h.cell(state):null;
        boolean left=(m&LEFT)!=0,right=(m&RIGHT)!=0;
        boolean branch=(m&DEPTH)!=0 && Integer.bitCount(sides)>1;
        boolean replace=switch(name){
            case ROLLER,SUSHI -> corner(sides);
            case "district_queue_post" -> true;
            case "district_caution_line","district_cable_tray","district_joint_strip","district_ceiling_track" -> branch;
            case "district_gas_pipe" -> (m&(SIDES|SPECIAL))!=0;
            default -> false;
        };
        boolean counter = name.equals("district_chilled_counter");
        var trimL = counter ? counterReturn(key.layout.left) : null;
        var trimR = counter ? counterReturn(key.layout.right) : null;
        var result=new ArrayList<BakedQuad>(base.size()+16);
        if(!replace) for(var q:base) {
            Bounds box=Bounds.of(q,turns);
            if (name.equals(Escalator.RUN) && (m&SPECIAL)!=0) {
                var sprite = q.materialInfo().sprite().contents().name().getPath();
                // The cheek of a stationary tread and the skirt can share exactly the
                // same plane. Test material as well as position so we keep the skirt.
                if (sprite.equals("block/district/tread_pair") || sprite.equals("block/district/flint")
                        && (cell[0]==0 ? box.x>=2 : box.X<=14)) continue;
            }
            if(remove(name,box,m,cell))continue;
            if (counter && box.y==2 && box.Y==14 && box.z==1 && box.Z==13
                    && ((trimL!=null && box.edge(true)) || (trimR!=null && box.edge(false)))) continue;
            if((key.type==null || key.type==net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock()) && (
                    covered(key.layout.left,f.getCounterClockWise(),box,turns,true)
                    || covered(key.layout.right,f.getClockWise(),box,turns,false)))continue;
            result.add(q);
        }
        if(key.side!=null)return List.copyOf(result);
        if(name.equals("district_landing") || name.equals("district_mall_escalator")) {
            if (name.equals(Escalator.RUN) && (m&SPECIAL)!=0) {
                if (key.type==null || key.type==net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())
                    result.addAll(library.tile(cell[0]==0?"pan_l":"pan_r",turns));
                if ((m&DOWN)==0) return List.copyOf(result);
            }
            String prefix=name.equals("district_mall_escalator")?"run_":(m&UP)!=0?"landing_high_":"landing_low_";
            String socket=prefix+(cell[0]==0?"l":"r");
            if(key.type==null || key.type==net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())result.addAll(library.tile(socket,turns));
            if(key.type==null || key.type==net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock())result.addAll(library.tile(socket+"_glass",turns));
            return List.copyOf(result);
        }
        if(key.type!=null && key.type!=net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())return List.copyOf(result);
        var parts=new Parts(result,turns);
        switch(name) {
            case "district_mullion" -> parts.pair("transom",m);
            case "district_shutter_guide" -> parts.pair("guide",m);
            case "district_metal_lintel" -> parts.add("jamb");
            case "district_i_column" -> {
                for(int i=0;i<4;i++) {
                    int flag=1<<i;
                    String part=(flag&SIDES)!=0?"web":"flange";
                    if((m&flag)!=0)parts.add(part,i+1);
                    if(((m>>END_SHIFT)&flag)!=0)parts.add("brace_"+part,i+1);
                }
            }
            case "district_gas_pipe" -> {
                if(replace){parts.add("gas_union");parts.pair("gas",m);
                    if((m&UP)!=0 || (m&SIDES)==0)parts.add("gas_u");
                    if((m&DOWN)!=0)parts.add("gas_d");
                    if((m&SPECIAL)!=0)parts.add("meter");}
            }
            case "district_partition","district_meeting_glass" -> {
                if(name.equals("district_partition"))parts.arms(cell[1]==0?"partition_base":"partition_top",m&SIDES);
                if((m&FRONT)!=0)parts.add("partition_branch");
                if((m&BACK)!=0)parts.add("partition_return");
            }
            case ROLLER,SUSHI -> {
                if(replace)parts.add(name.equals(ROLLER)?"roller_turn":"sushi_turn", switch(sides){case 3->0;case 6->1;case 12->2;default->3;});
                parts.arms("belt_adapter",m>>END_SHIFT);
            }
            case "district_queue_post" -> {parts.add("queue_base");parts.arms(((HomeBlock)state.getBlock()).mode(state)==0?"queue_tarp":"queue_oxide",sides);}
            case "district_caution_line","district_cable_tray","district_joint_strip","district_ceiling_track" -> {
                if(replace){String prefix=switch(name){case "district_caution_line"->"tape";case "district_cable_tray"->"tray";case "district_joint_strip"->"joint";default->"track";};
                    parts.add(prefix+"_hub");parts.arms(prefix+"_arm",sides);
                    if(prefix.equals("tray"))parts.arms("tray_rim",15^sides);
                }
            }
            case "district_rail_spot" -> {parts.arms("spot_socket",m&SIDES);parts.arms("track_arm",m&DEPTH);}
            case "district_pipe_riser","district_flanged_pipe" -> {
                parts.arms("pipe_arm",name.equals("district_pipe_riser")?sides:m&DEPTH);
                if((m&UP)!=0)parts.add("pipe_up");if((m&DOWN)!=0)parts.add("pipe_down");
            }
            case "district_chilled_counter" -> {
                if (trimL!=null) parts.add(trimL+"_l");
                if (trimR!=null) parts.add(trimR+"_r");
            }
            case "district_ramen_table" -> parts.pair("ramen",m);
            case "district_boardroom" -> {
                if(left){parts.add("table_support",2);parts.add("table_wire");}
                if(right)parts.add("table_support");
                if((m&FRONT)!=0)parts.add("desk_spine");if((m&BACK)!=0)parts.add("desk_spine",2);
            }
            case "district_pallet_rack" -> {if(left)parts.add("rack_"+cell[1]);}
            case "district_bakery_rack" -> {if(left)parts.add("bread_rebate_"+cell[1]);}
            case "district_window_seat" -> {if(left && cell[1]==0)parts.add("window_apron");}
            case "district_net_cafe" -> {if(left && cell[1]==0)parts.add("net_panel");}
            case "district_clothing_rail" -> parts.pair(cell[1]==0?"clothes_foot":"clothes",m);
            case "district_reading_desk" -> parts.pair("reading",m);
            case "district_coffee_bar" -> parts.arms("bar_joint",m&SIDES);
            case "district_maintenance_rail" -> parts.pair("rail_stop",SIDES^sides);
            case "district_cove_light" -> parts.pair("cove",SIDES^sides);
            case "district_shop_crane" -> parts.add("cable_eye");
            case "district_hoist_hook" -> parts.add("shackle");
            case "district_skywalk_frame" -> {
                String a=cell[1]==0?"base":cell[1]==1?"bar":"head";
                if((m&FRONT)!=0)parts.add("sky_"+a+(cell[0]==1?"":cell[0]==0?"_l":"_r"));
                if((m&BACK)!=0)parts.add("sky_"+a+(cell[0]==1?"":cell[0]==0?"_r":"_l"),2);
            }
            case "district_glass_arcade" -> {
                if(cell[1]==1){if((m&FRONT)!=0)parts.add("ridge_end");if((m&BACK)!=0)parts.add("ridge_end",2);}
                else if(cell[0]==0||cell[0]==4){
                    if((m&FRONT)!=0)parts.add(cell[0]==0?"arch_l":"arch_r");
                    if((m&BACK)!=0)parts.add(cell[0]==0?"arch_r":"arch_l",2);
                }
            }
            case "fridge_surround" -> parts.pair("cupboard",m>>END_SHIFT);
            case "wardrobe","drawer_chest" -> {if(cell[1]==0)parts.pair("cabinet",m);}
            case "konbini_freezer" -> parts.pair("freezer",m);
            case "pendant_lamp_bar" -> parts.pair("lamp",m);
        }
        return List.copyOf(result);
    }
    private static boolean remove(String name,Bounds b,int m,int[] cell) {
        boolean l=(m&LEFT)!=0,r=(m&RIGHT)!=0;
        return switch(name) {
            case "district_partition" -> (l&&b.X<=3 || r&&b.x>=13) && cell[1]==0 && b.y<2 && b.Y<=2;
            // Only the two short bag-shelf hangers move. Do not clip the pedestal,
            // the suspended shelf, or the full-width laminate on top.
            case "district_ramen_table" -> b.y>=8 && b.Y<=12 && b.z>=10 && b.Z<=14.5
                    && (l && b.X<=2 || r && b.x>=14);
            case "district_boardroom" -> b.y<11 && b.Y<=11 && (l&&b.X<=6 || r&&b.x>=9);
            case ROLLER,SUSHI -> b.Y<=9 && ((m&UP)!=0 && b.X<=3 || (m&DOWN)!=0 && b.x>=13);
            case "district_pallet_rack" -> l&&b.X<=2;
            case "district_bakery_rack" -> l && b.X<=2 && b.z>=1 && (b.Z<=3 || b.z>=10 && b.Z<=12)
                    && (b.Y-b.y>=13 || b.y==b.Y && (b.y==0 || b.y==(cell[1]==0?16:14)) && b.Z-b.z==2);
            case "district_window_seat" -> l && cell[1]==0 && b.X<=2.5 && b.Y<=11 && b.z>=2.5
                    && (b.z>=13.5 && (b.Y-b.y>=10 || b.Y==b.y && b.Z-b.z==1.5)
                        || b.y>=4 && b.Y<=5 && b.Z<=13.5);
            case "district_net_cafe" -> l && b.X<=2.5 && b.z>=2 && b.y>=(cell[1]==0?2:0)
                    && (cell[1]==0 || b.Y<=14 && b.y<14);
            case "district_drugstore_shelf","district_stock_rack","district_sneaker_wall","district_bottle_shelf" -> l&&b.X<=1&&b.z>=1;
            case "district_clothing_rail" -> l&&b.X<=3 || r&&b.x>=13;
            case "district_freezer_island","district_deli_case","district_produce_bin" -> l&&b.X<=1&&b.y>=8&&b.Y<=12&&b.Z>=15;
            case "district_reading_desk" -> l&&b.X<=2.5&&b.Y<=11;
            case "district_record_bin" -> l&&b.X<=1&&b.y>=8&&b.Y<=12;
            // The authored socket starts at z=9. Only this separate section of
            // the side rail changes; the full-width comb plate stays in both poses.
            case "district_landing" -> (m&(UP|DOWN))!=0 && b.z>=9 && (b.X<=2 || b.x>=14);
            default -> false;
        };
    }
    private final class Parts {
        final List<BakedQuad> target;
        final int turns;
        Parts(List<BakedQuad> list,int turns){target=list;this.turns=turns;}
        void add(String name){add(name,0);}
        void add(String name,int extra){target.addAll(library.tile(name,turns+extra));}
        void pair(String name,int mask){if((mask&LEFT)!=0)add(name+"_l");if((mask&RIGHT)!=0)add(name+"_r");}
        void arms(String name,int bits){for(int i=0;i<4;i++)if((bits&(1<<i))!=0)add(name,i+1);}
    }
}
