package com.example.client;

/** Text-only additions. Existing timing parameters, unit index and phase colours stay in PvPOverlayConfig. */
public final class JumpResetSettings {
    public String prefixMode="standard",customPrefix="",separatorMode="colon",customSeparator="";
    public String prefixColor="#FFFFFF";
    public String perfectLabel="",earlyLabel="",lateLabel="";
    public String customUnit="";
    public boolean spaceBeforeUnit=true,showSign=true,shadow=false;
    public boolean separateValueColors=false;
    public String numberColor="#FFFFFF",unitColor="#FFFFFF";
    public TextAppearance appearance=new TextAppearance();

    public void repair(){
        prefixMode=TextAppearance.valid(prefixMode,DistanceDisplaySettings.PREFIX_OPTIONS,"standard");
        separatorMode=TextAppearance.valid(separatorMode,DistanceDisplaySettings.SEPARATOR_OPTIONS,"colon");
        customPrefix=DistanceDisplaySettings.sanitize(customPrefix,32);
        customSeparator=DistanceDisplaySettings.sanitize(customSeparator,16);
        perfectLabel=DistanceDisplaySettings.sanitize(perfectLabel,32);
        earlyLabel=DistanceDisplaySettings.sanitize(earlyLabel,32);
        lateLabel=DistanceDisplaySettings.sanitize(lateLabel,32);
        customUnit=DistanceDisplaySettings.sanitize(customUnit,16);
        prefixColor=PvPOverlayConfig.normalizeColorHex(prefixColor,"#FFFFFF");
        numberColor=PvPOverlayConfig.normalizeColorHex(numberColor,"#FFFFFF");
        unitColor=PvPOverlayConfig.normalizeColorHex(unitColor,"#FFFFFF");
        if(appearance==null)appearance=new TextAppearance();
        appearance.repair();
    }
}
