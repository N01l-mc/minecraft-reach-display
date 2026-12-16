package com.example.client;

import net.minecraft.client.gui.GuiGraphics;

/** Non-overlapping horizontal spans, at most 2*radius+one centre band. */
public final class RoundedGroupBox {
    private RoundedGroupBox(){}
    public static int inset(int radius,int row){
        if(radius<=0||row>=radius)return 0;
        double dy=radius-row-.5;
        return Math.max(0,(int)Math.ceil(radius-Math.sqrt(Math.max(0,radius*(double)radius-dy*dy))-.5));
    }
    public static void draw(GuiGraphics g,int x,int y,int w,int h,int radius,int background,int border){
        if(w<=0||h<=0)return;
        int r=Math.max(0,Math.min(radius,Math.min(w,h)/2));
        if((background>>>24)>0){
            if(h>2*r)g.fill(x,y+r,x+w,y+h-r,background);
            for(int i=0;i<r;i++){
                int a=inset(r,i);
                g.fill(x+a,y+i,x+w-a,y+i+1,background);
                g.fill(x+a,y+h-i-1,x+w-a,y+h-i,background);
            }
        }
        if((border>>>24)==0)return;
        if(r==0){g.renderOutline(x,y,w,h,border);return;}
        if(h>2*r){
            g.fill(x,y+r,x+1,y+h-r,border);
            if(w>1)g.fill(x+w-1,y+r,x+w,y+h-r,border);
        }
        for(int i=0;i<r;i++){
            int a=inset(r,i),span=w-2*a;
            int edge=i==0?span:Math.min(span,Math.max(1,inset(r,i-1)-a));
            for(int yy:new int[]{y+i,y+h-i-1}){
                if(edge*2>=span)g.fill(x+a,yy,x+w-a,yy+1,border);
                else {g.fill(x+a,yy,x+a+edge,yy+1,border);g.fill(x+w-a-edge,yy,x+w-a,yy+1,border);}
            }
        }
    }
}
