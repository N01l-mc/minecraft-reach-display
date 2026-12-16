package com.example.client;

/** Common per-module presentation; independent of combat state. */
public final class TextAppearance {
    public static final String[] IDLE_MODES={"standard","custom","hide"};
    public String idleMode="standard";
    public String customIdle="";
    public int opacityPercent=100;
    public boolean stableWidth=true;

    public void repair() {
        idleMode=valid(idleMode,IDLE_MODES,"standard");
        customIdle=DistanceDisplaySettings.sanitize(customIdle,32);
        opacityPercent=PvPOverlayConfig.clampInt(opacityPercent,0,100);
    }
    public String idleText(){return "custom".equals(idleMode)?customIdle:"-";}
    public boolean hideIdle(){return "hide".equals(idleMode);}
    public static String valid(String value,String[] options,String fallback) {
        for(String option:options) if(option.equals(value))return option;
        return fallback;
    }
    public static int opacity(int color,int percent) {
        int alpha=Math.round((color>>>24)*Math.max(0,Math.min(100,percent))/100f);
        return ((alpha==0?0:Math.max(4,alpha))<<24)|(color&0xFFFFFF);
    }
    public static String separator(String mode,String custom) {
        return switch(mode) {
            case "equals" -> " = "; case "pipe" -> " | "; case "dash" -> " - ";
            case "space" -> " "; case "none" -> ""; case "custom" -> custom; default -> ": ";
        };
    }
}
