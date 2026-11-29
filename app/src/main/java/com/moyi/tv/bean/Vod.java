package com.moyi.tv.bean;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class Vod implements Serializable {

    @SerializedName(value = "vod_id", alternate = {"id"})
    public String id = "";
    @SerializedName(value = "vod_name", alternate = {"name"})
    public String name = "";
    @SerializedName(value = "vod_pic", alternate = {"pic"})
    public String pic = "";
    @SerializedName(value = "vod_remarks", alternate = {"remarks"})
    public String remarks = "";
    @SerializedName(value = "vod_year")
    public String year = "";
    @SerializedName(value = "vod_area")
    public String area = "";
    @SerializedName(value = "vod_actor")
    public String actor = "";
    @SerializedName(value = "vod_director")
    public String director = "";
    @SerializedName(value = "vod_content", alternate = {"content", "desc"})
    public String content = "";
    @SerializedName(value = "vod_play_from")
    public String playFrom = "";
    @SerializedName(value = "vod_play_url")
    public String playUrl = "";

    public String siteKey = "";
    public String siteName = "";

    public transient List<Flag> flags = new ArrayList<>();

    public String display() {
        if (remarks != null && !remarks.isEmpty()) return remarks;
        if (year != null && !year.isEmpty()) return year;
        return "";
    }
}
