package com.undeadrealm.ballistics.client;

import com.google.gson.Gson;
import com.undeadrealm.ballistics.TabletPacket;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import java.util.List;

@EventBusSubscriber(modid="undead_realm_ballistics", value=Dist.CLIENT)
public final class FieldTablet extends Screen {
    private static final KeyMapping KEY=new KeyMapping("key.urb.tablet",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_F9,"key.categories.urb");
    private static final Gson JSON=new Gson();
    private static final String[] TITLES={"Flights","Company","Crew","Fleet","Bank","Support","Relay","Satellite","Weekly goal","Contracts","Orders"};
    private static final int[] NAV={0,1,2,3,4,5,10};
    private static final int INK=0xff101c25, PANEL=0xff1b2b37, EDGE=0xff38505c, PAPER=0xfff3f3e9,
        DIM=0xffafc0c9, SEA=0xff75e1cc, GOLD=0xffffc466, WARN=0xffff9376, DARK=0xff0a141d;
    private static final Set<String> MONEY=Set.of("deposit","bundles","withdraw","cap","reserve");
    private static final Set<String> LOCATION=Set.of("hiredeploy","deploy","insert","redirect","recon");
    private static final Set<String> DANGER=Set.of("kick","handover","disband","release","leave","cancel");
    private record Entry(String title,String command,String subtitle,String help) {
        String key(){return command.isEmpty()?"."+title:command;}
        String order(){
            int start=command.startsWith("!squad ")?7:command.startsWith("squad ")?6:0;
            int end=command.indexOf(' ',start);
            return command.substring(start,end<0?command.length():end);
        }
        boolean navigation(){return Set.of("view","roster","select").contains(order());}
        boolean rescue(){return order().equals("beacon") || order().equals("emergency");}
        boolean editable(){return command.contains("$");}
        String longText(){return title+(subtitle.isEmpty()?"":" • "+subtitle);}
        static Entry from(String[] row) {
            String[] parts=row[0].replaceAll("§.","").split(" • |  /  ",2);
            String subtitle=row.length>=3 && !row[2].isBlank()?row[2]:parts.length==2?parts[1]:"";
            String help=row.length>3?row[3]:"";
            if(row[1].startsWith("@chat ")) {
                subtitle=parts[0]; parts[0]="/squad "+row[1].substring(6);
            }
            return new Entry(parts[0],row[1],subtitle,help);
        }
    }
    private final List<Entry> entries=new ArrayList<>();
    private int page,offset,capacity,x,y,w,h,listX,listW,detailX,detailW,top,bottom,detailEnd;
    private String status="",subject="",feedback="",error="",search="",first="",second="",choice="",tip="";
    private int tipY;
    private long received;
    private boolean custom,queued,rebuilding,filterDirty,mouseDown;
    private long submitted;
    private int matchCount;
    private static final Map<String,int[]> ICONS=Map.of(
        "Flights",new int[]{8,8,28,127,8,28,8},
        "Company",new int[]{62,65,73,93,73,34,28},
        "Crew",new int[]{28,28,28,0,62,127,99},
        "Fleet",new int[]{62,34,65,127,93,127,34},
        "Bank",new int[]{8,28,62,127,42,42,127},
        "Support",new int[]{28,28,127,127,127,28,28},
        "Orders",new int[]{127,65,93,65,93,65,127});
    private void icon(GuiGraphics g,String name,int ix,int iy,int ink) {
        int[] bits=ICONS.get(name);
        for(int i=0;i<7;i++)for(int j=0;j<7;j++)
            if((bits[i]&(1<<j))!=0)g.fill(ix+j,iy+i,ix+j+1,iy+i+1,ink);
    }
    private Entry selected;
    private EditBox field,zField,filter;
    private Runnable afterClick;

    @EventBusSubscriber(modid="undead_realm_ballistics",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) {
            event.register(KEY);
            TabletPacket.display=FieldTablet::show;
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        while(KEY.consumeClick()) if(mc.screen==null && mc.player!=null)mc.player.connection.sendCommand("squad");
    }
    private static void show(String json) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null)return;
        String[][] model=JSON.fromJson(json,String[][].class);
        boolean open=model[0][0].equals("open");
        int page=Integer.parseInt(model[0][1]);
        if(mc.screen instanceof FieldTablet t) {
            if(!open && t.page!=page)return;
            t.refresh(model,page,open);
            t.rebuildWidgets();
        } else if(open && mc.screen==null) {
            FieldTablet t=new FieldTablet();
            t.refresh(model,page,true);
            mc.setScreen(t);
        }
    }
    private FieldTablet(){super(Component.literal("Field tablet"));}
    private void refresh(String[][] model,int next,boolean open) {
        String name=model[0].length>3?model[0][3]:"";
        boolean changed=next!=page || !name.equals(subject);
        page=next; subject=name; status=model[0][2]; received=System.currentTimeMillis();
        entries.clear();
        feedback="";
        for(int i=1;i<model.length;i++) {
            var row=model[i];
            if(row.length>2 && row[2].equals("feedback"))feedback=row[0];
            else entries.add(Entry.from(row));
        }
        if(open)queued=false;
        if(changed || open && !feedback.startsWith("§6")) {
            offset=0; search=""; selected=null;
        }
        Entry current=selected;
        selected=current==null?null:entries.stream().filter(e->e.key().equals(current.key())).findFirst().orElse(null);
        if(selected==null) {
            clearDraft();
            selected=defaultEntry();
        }
        if(open)error="";
    }
    private Entry defaultEntry() {
        var items=matching();
        if(items.isEmpty())return null;
        if(page==0 || page==1)for(Entry e:items)if(e.order().equals("create"))return e;
        if(!subject.isEmpty() && items.size()>1 && items.getFirst().order().equals("roster"))return items.get(1);
        return items.getFirst();
    }
    private void clearDraft(){first=second=choice=error="";custom=false;}
    private boolean searchable(){return page==10 || (page==2 || page==3 || page==1) && subject.isEmpty() && entries.size()>6;}
    private List<Entry> matching(){
        if(search.isBlank())return entries;
        String term=search.toLowerCase(Locale.ROOT);
        return entries.stream().filter(e->(e.longText()+" "+e.help).toLowerCase(Locale.ROOT).contains(term)).toList();
    }
    private void send(String command) {
        if(minecraft.player!=null)minecraft.player.connection.sendCommand(command);
    }
    @Override public void removed(){send("squad close");super.removed();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int a,int b,float partial){}
    private void choose(Entry entry) {
        if(entry.navigation()){send(entry.command);return;}
        if(!entry.equals(selected))clearDraft();
        selected=entry; feedback="";
        rebuildWidgets();
        if(field!=null)setFocused(field);
    }
    private boolean coordinates(){return selected!=null && (selected.rescue()?custom:selected.editable() && LOCATION.contains(selected.order()));}
    private void submit() {
        Entry e=selected;
        if(e==null || e.command.isBlank() || queued)return;
        if(e.navigation()){send(e.command);return;}
        if(e.command.startsWith("@chat ")) {
            minecraft.setScreen(new ChatScreen("/squad "+e.command.substring(6)+" "));
            return;
        }
        String action=e.command.replaceFirst("^!","");
        String value=first.trim(), z=second.trim();
        error="";
        if(coordinates()) {
            try {
                if(Math.abs(Long.parseLong(value))>=29999900 || Math.abs(Long.parseLong(z))>=29999900 ||
                   !value.matches("-?[0-9]+") || !z.matches("-?[0-9]+"))throw new NumberFormatException();
            }catch(NumberFormatException bad){error="Enter whole X and Z coordinates inside the world.";return;}
            value+=" "+z;
            if(e.rescue())action+=" $";
        } else if(e.editable()) {
            boolean money=MONEY.contains(e.order());
            int min=e.order().equals("create") || e.order().equals("tower")?2:1;
            int max=Set.of("squad","rename").contains(e.order())?20:24;
            if(money && !value.matches("[0-9]{1,9}"))error="Enter an amount in whole numbers.";
            if(!money && !value.matches("[A-Za-z0-9_-]{"+min+","+max+"}"))error="Use "+min+"–"+max+" letters, digits, _ or -.";
            if(!error.isEmpty()){setFocused(field);return;}
        }
        if(action.startsWith("@")) {
            if(choice.isBlank()){error="Choose an option first.";return;}
            if(action.startsWith("@crew "))action="squad crew "+action.substring(6)+" "+choice;
            else {
                String id=action.substring(8);
                action=choice.equals("kick") || choice.equals("handover")?"squad "+choice+" "+id:"squad rank "+id+" "+choice;
            }
        }
        if(!action.startsWith("squad "))onClose();
        else {queued=true;submitted=System.currentTimeMillis();feedback="Sending order…";}
        send(action.replace("$",value));
    }
    @Override public void tick() {
        if(filterDirty){filterDirty=false;rebuildWidgets();}
        if(queued && System.currentTimeMillis()-submitted>2000){queued=false;feedback="Check order status before retrying.";}
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        // Rebuild only after Minecraft finishes focusing the old widget.
        mouseDown=true;
        boolean handled;
        try {handled=super.mouseClicked(mx,my,button);} finally {mouseDown=false;}
        if(afterClick!=null){Runnable run=afterClick;afterClick=null;run.run();}
        return handled;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) {
            if(field!=null && field.isFocused() && zField!=null){setFocused(zField);return true;}
            if(getFocused() instanceof EditBox input && input!=filter){submit();return true;}
        }
        if(key==GLFW.GLFW_KEY_ESCAPE && (!subject.isBlank() || page>=6 && page<=9)) {
            send(subject.isBlank()?"squad view 5":"squad roster "+page);return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    private void scroll(int step){
        int next=Math.clamp(offset+step,0,Math.max(0,matching().size()-capacity));
        if(next!=offset){offset=next;rebuildWidgets();}
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy) {
        if(dy==0)return false;
        scroll(dy<0?1:-1);return true;
    }
    @Override protected void rebuildWidgets(){
        var old=getFocused();
        int focus=old==null?0:old==field?1:old==zField?2:old==filter?3:0;
        int cursor=old instanceof EditBox box?box.getCursorPosition():0;
        rebuilding=true;
        super.rebuildWidgets();
        rebuilding=false;
        EditBox active=focus==1?field:focus==2?zField:focus==3?filter:null;
        if(active!=null){setFocused(active);active.setCursorPosition(Math.min(cursor,active.getValue().length()));}
    }

    private EditBox box(int bx,int by,int bw,String name,String value,int limit,java.util.function.Consumer<String> responder){
        EditBox box=new EditBox(font,bx,by,bw,17,Component.literal(name));
        box.setHint(Component.literal(name));box.setMaxLength(limit);box.setValue(value);
        box.setResponder(s->{if(!rebuilding)responder.accept(s);});
        return addRenderableWidget(box);
    }
    private String fit(String text,int pixels) {
        return font.width(text)<=pixels?text:font.plainSubstrByWidth(text,Math.max(0,pixels-8))+"…";
    }
    private void label(GuiGraphics g,String text,int x,int y,int color){g.drawString(font,text,x,y,color,false);}
    private enum Kind { NAV, ROW, SMALL, MAIN, RISK }
    private void button(int bx,int by,int bw,int bh,String text,String sub,Kind kind,boolean chosen,String help,Runnable click) {
        addRenderableWidget(new Button(bx,by,bw,bh,Component.literal(text),b->{
            if(mouseDown)afterClick=click;else click.run();
        },supplier->supplier.get()) {
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
                boolean hot=isHoveredOrFocused();
                boolean row=kind==Kind.ROW, nav=kind==Kind.NAV;
                boolean primary=kind==Kind.MAIN || kind==Kind.RISK;
                int bg=primary?(hot?PAPER:kind==Kind.RISK?WARN:SEA):chosen?0xff20524f:hot?0xff314858:row?PANEL:nav?DARK:EDGE;
                g.fill(bx,by,bx+bw,by+bh,bg);
                if(chosen && (nav||row))g.fill(bx,by,bx+2,by+bh,SEA);
                boolean glyph=nav && bw>=65;
                int space=bw-(row?14:glyph?20:nav?9:4);
                if(glyph)icon(g,text,bx+6,by+(bh-7)/2,chosen?SEA:DIM);
                String caption=fit(text,space);
                int xx=nav?bx+(glyph?17:5):row?bx+7:bx+(bw-font.width(caption))/2;
                int yy=by+(bh-8)/2;
                label(g,caption,xx,row&&!sub.isEmpty()?yy-5:yy,primary?DARK:chosen?SEA:PAPER);
                if(row && !sub.isEmpty())label(g,fit(sub,space),xx,yy+5,chosen?PAPER:DIM);
                if(!chosen && isHovered() && (!help.isEmpty() || !caption.equals(text) || font.width(sub)>space)) {
                    tip=help.isEmpty()?text+(sub.isEmpty()?"":" • "+sub):help;
                    tipY=by;
                }
            }
        });
    }
    private void small(int bx,int by,int bw,String title,boolean active,Runnable run){
        button(bx,by,bw,17,title,"",Kind.SMALL,active,"",run);
    }
    @Override protected void init() {
        w=Math.min(width-8,548); h=Math.min(height-8,333);
        x=(width-w)/2;y=(height-h)/2;top=y+27;bottom=y+h-24;
        int rail=Math.clamp(w/6,58,83);
        listX=x+rail+5; listW=(w-rail-15)*47/100;
        detailX=listX+listW+10;detailW=x+w-detailX-8;
        field=zField=filter=null;
        int step=Math.min(31,(bottom-top-3)/7);
        for(int i=0;i<NAV.length;i++) {
            int n=NAV[i];
            boolean active=n==page || n==5 && page>=6 && page<=9;
            button(x+2,top+step*i,rail-3,step-2,TITLES[n],"",Kind.NAV,active,n==10?"All /squad commands":"",()->send("squad view "+n));
        }
        small(x+w-24,y+4,19,"X",false,this::onClose);
        int sy=top;
        if(searchable()) {
            filter=box(listX+1,sy+1,listW-2,page==10?"Find order…":"Find name…",search,36,s->{
                search=s;offset=0;clearDraft();selected=defaultEntry();filterDirty=true;
            });
            sy+=21;
        }
        var items=matching();
        matchCount=items.size();
        int rowH=h<251?24:27;
        capacity=Math.max(1,(bottom-sy-21)/rowH);
        offset=Math.clamp(offset,0,Math.max(0,items.size()-capacity));
        for(int i=0;i<capacity && offset+i<items.size();i++) {
            Entry e=items.get(offset+i);
            String hover=e.help;
            String secondary=page==10?e.help.split(" • ",2)[0]:e.subtitle;
            button(listX,sy+i*rowH,listW,rowH-2,e.title,secondary,Kind.ROW,e.equals(selected),hover,()->choose(e));
        }
        if(items.size()>capacity) {
            small(listX,bottom-19,22,"<",false,()->scroll(-capacity));
            small(listX+listW-22,bottom-19,22,">",false,()->scroll(capacity));
        }
        detailEnd=bottom-3;
        if(selected!=null && !selected.command.isEmpty())form(selected);
        else if(selected!=null && selected.help.contains("Deposit in Bank")) {
            detailEnd-=21;
            button(detailX,detailEnd,detailW,21,"Open Bank","",Kind.MAIN,false,"",()->send("squad view 4"));
        }
    }
    private void form(Entry e){
        String op=e.order();
        String action=switch(op) {
            case "@chat" -> "Open in chat";
            case "@crew" -> choice.isEmpty()?"Choose role":"Assign "+choice;
            case "@member" -> choice.isEmpty()?"Choose action":"Confirm "+choice;
            case "emergency" -> "Call UH-60 • 72 RC";
            case "beacon" -> "Use 1 beacon";
            case "hire" -> "Hire • 36 RC";
            case "hiredeploy" -> "Hire • 45 RC";
            case "create" -> "Create company";
            case "home" -> "Set home here";
            case "squad" -> e.editable()?"Save squad":e.title;
            case "rename" -> "Save callsign";
            case "register" -> "Register vehicle";
            case "tower" -> e.editable()?"Place tower":e.title;
            case "crew" -> "Clear assignment";
            case "kit" -> "Equip A.R.K.";
            case "bundles" -> "Deposit bundles";
            case "withdraw" -> "Withdraw RC";
            case "reserve" -> "Set reserve";
            case "cap" -> "Save limit";
            case "supply" -> e.subtitle.contains("ON")?"Disable supplies":"Enable supplies";
            case "select","view","roster" -> "Open";
            case "job" -> e.command.endsWith(" 4")?"Submit":"Accept contract";
            case "deposit" -> e.editable()?"Deposit RC":"Deposit all";
            default -> e.command.startsWith("!")?"Confirm "+op:e.title;
        };
        int bx=detailX, bw=detailW;
        detailEnd-=21;
        button(bx,detailEnd,bw,21,action,"",DANGER.contains(op)||DANGER.contains(choice)?Kind.RISK:Kind.MAIN,false,"",this::submit);
        if(e.command.startsWith("@crew ") || e.command.startsWith("@member ")) {
            String[] options=op.equals("@crew")?new String[]{"pilot","driver","gunner"}:
                new String[]{"recruit","member","officer","commander","handover","kick"};
            int cols=op.equals("@crew") && bw>132?3:2;
            detailEnd-=((options.length+cols-1)/cols)*20+3;
            for(int i=0;i<options.length;i++){
                String v=options[i];
                small(bx+i%cols*(bw+2)/cols,detailEnd+i/cols*20,(bw+2)/cols-2,v,choice.equals(v),()->{choice=v;error="";rebuildWidgets();});
            }
        }
        if(e.editable() || coordinates()){
            detailEnd-=24;
            int half=(bw-6)/2;
            boolean coords=coordinates();
            String hint=coords?"X":switch(op){
                case "create","disband"->"Company name";
                case "squad"->"Squad name";
                case "invite"->"Player name";
                case "tower"->"Tower name";
                case "rename"->"Callsign";
                case "bundles"->"Bundle count";
                default->"Amount in RC";
            };
            field=box(bx+1,detailEnd+2,coords?half:bw-2,hint,first,coords?9:24,s->{first=s;error="";});
            if(coords)zField=box(bx+bw-half-1,detailEnd+2,half,"Z",second,9,s->{second=s;error="";});
            if(MONEY.contains(op)) {
                detailEnd-=19;
                int[] amounts=op.equals("bundles")?new int[]{1,8,64}:new int[]{9,36,72};
                for(int i=0;i<3;i++){
                    String val=""+amounts[i];
                    small(bx+i*(bw+2)/3,detailEnd,(bw+2)/3-2,val,false,()->field.setValue(val));
                }
            }
        }
        if(e.rescue()){
            detailEnd-=20;
            small(bx,detailEnd,(bw-2)/2,"Base",!custom,()->{custom=false;error="";rebuildWidgets();});
            small(bx+(bw+2)/2,detailEnd,bw/2-1,"X Z",custom,()->{custom=true;error="";rebuildWidgets();setFocused(field);});
        }
    }
    // A small rotorcraft silhouette drawn at the GUI pixel scale.
    private void aircraft(GuiGraphics g,int left,int base) {
        g.fill(left,base,left+detailW,base+32,0xff12232e);
        int a=left+(detailW-95)/2,t=base+4;
        for(int i=6;i<detailW-2;i+=10)g.fill(left+i,base+25,left+i+2,base+26,EDGE);
        g.fill(a+33,t,a+90,t+1,SEA);
        g.fill(a+60,t,a+63,t+7,SEA);
        g.fill(a+45,t+5,a+69,t+9,SEA);
        g.fill(a+39,t+8,a+76,t+17,SEA);
        g.fill(a+45,t+16,a+80,t+19,SEA);
        g.fill(a+75,t+10,a+79,t+17,SEA);
        g.fill(a+78,t+13,a+85,t+17,SEA);
        g.fill(a+83,t+14,a+87,t+16,SEA);
        g.fill(a+14,t+9,a+43,t+12,SEA);
        g.fill(a+10,t+3,a+14,t+10,SEA);
        g.fill(a+13,t+7,a+17,t+11,SEA);
        g.fill(a+7,t+5,a+17,t+6,PAPER);
        g.fill(a+11,t+1,a+12,t+10,PAPER);
        for(int i:new int[]{48,55,62,69})g.fill(a+i,t+9,a+i+5,t+13,INK);
        for(int i:new int[]{48,73})g.fill(a+i,t+19,a+i+3,t+22,DIM);
        g.fill(a+39,t+12,a+44,t+13,PAPER);g.fill(a+41,t+10,a+42,t+15,PAPER);
    }
    private void detail(GuiGraphics g,int mx,int my){
        int dy=top+6;
        if(selected==null){label(g,"No matches",detailX,dy,DIM);return;}
        Entry e=selected;
        String title=page==10?"/squad "+e.subtitle:e.title;
        String heading=subject.isEmpty()?TITLES[page]:subject;
        label(g,fit(heading,detailW),detailX,dy,SEA);dy+=15;
        String body=e.help;
        if(e.navigation())body=e.order().equals("select")?"Open this record for orders and assignments.":"Open this section.";
        if(e.command.startsWith("@member ") && !choice.isEmpty())
            body=switch(choice){
                case "handover"->"You become an officer. "+e.title+" takes command.";
                case "kick"->"Remove "+e.title+" and their registered assets.";
                default->"Set "+e.title+" to "+choice+".";
            };
        if(e.rescue() && custom)body="Use a clear landing zone. 20s prep, then approach. Board within 60s.";
        int max=detailEnd-4;
        if(field!=null) {
            max-=11;
            label(g,coordinates()?"Destination X / Z":fit(field.getMessage().getString(),detailW),detailX,max,SEA);
        }
        var lines=font.split(Component.literal(title),detailW);
        var help=font.split(Component.literal(body),detailW);
        if((e.rescue() || e.subtitle.startsWith("UH-60")) && max-dy>=lines.size()*10+help.size()*10+58){
            aircraft(g,detailX,dy);dy+=37;
        }
        for(var line:lines)if(dy+9<=max){g.drawString(font,line,detailX,dy,PAPER,false);dy+=10;}
        if(page!=10 && !e.subtitle.isEmpty()) {
            dy+=2;
            for(var line:font.split(Component.literal(e.subtitle),detailW))if(dy+9<=max){g.drawString(font,line,detailX,dy,GOLD,false);dy+=10;}
        }
        if(page>=6 && page<=8 && title.endsWith("%)") && title.contains(" (")) {
            try {
                int percent=Integer.parseInt(title.substring(title.lastIndexOf(" (")+2,title.length()-2));
                g.fill(detailX,dy+3,detailX+detailW,dy+7,EDGE);
                g.fill(detailX,dy+3,detailX+detailW*Math.clamp(percent,0,100)/100,dy+7,SEA);
                dy+=10;
            } catch(NumberFormatException ignored) {}
        }
        dy+=6;
        for(var line:help){
            if(dy+9>max)break;
            g.drawString(font,line,detailX,dy,DIM,false);dy+=10;
        }
        if(mx>=detailX && mx<detailX+detailW && my>=top && my<detailEnd && dy+10>=max){
            tip=e.longText()+" "+body;tipY=top;
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        tip="";
        g.fill(0,0,width,height,0x83040b0f);
        g.fill(x-2,y-2,x+w+2,y+h+2,EDGE);
        g.fill(x,y,x+w,y+h,DARK);
        g.fill(x,y,x+w,y+24,INK);
        g.fill(x+6,y+6,x+9,y+18,SEA);
        label(g,"Field tablet",x+14,y+8,PAPER);
        String title=fit(status,w-115);
        label(g,title,x+w-31-font.width(title),y+8,DIM);
        g.fill(listX-3,top-2,detailX-5,bottom,INK);
        g.fill(detailX-4,top-2,x+w-3,bottom,PANEL);
        int size=matchCount;
        if(size>capacity){
            String count=(offset+1)+"–"+Math.min(size,offset+capacity)+" / "+size;
            label(g,count,listX+(listW-font.width(count))/2,bottom-14,DIM);
        }
        detail(g,mx,my);
        g.fill(x+3,bottom+1,x+w-3,bottom+2,EDGE);
        String message=System.currentTimeMillis()-received>6500?"Signal lost. Reopen with F9.":!error.isEmpty()?error:feedback;
        if(message.isEmpty())message=page==10?"Pick an order to edit in chat. Tab suggests arguments.":"Select an action to see its requirements.";
        label(g,fit(message,w-14),x+7,bottom+9,error.isEmpty()?DIM:WARN);
        if(my>bottom && font.width(message)>w-14){tip=message;tipY=bottom;}
        super.render(g,mx,my,partial);
        if(!tip.isEmpty() && !(getFocused() instanceof EditBox)){
            int tw=Math.min(w-16,Math.max(100,font.width(tip)+12));
            var lines=font.split(Component.literal(tip),tw-10);
            int tx=Math.clamp(mx-20,x+6,x+w-tw-6);
            int th=lines.size()*10+8;
            int ty=tipY-th-2;
            if(ty<2)ty=tipY+27;
            g.pose().pushPose();g.pose().translate(0,0,350);
            g.fill(tx,ty,tx+tw,ty+th,0xff060f15);
            g.fill(tx,ty,tx+2,ty+th,SEA);
            for(var line:lines){g.drawString(font,line,tx+6,ty+4,PAPER,false);ty+=10;}
            g.pose().popPose();
        }
    }
}
