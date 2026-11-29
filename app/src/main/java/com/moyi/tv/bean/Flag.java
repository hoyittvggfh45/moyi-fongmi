package com.moyi.tv.bean;

import java.util.ArrayList;
import java.util.List;

public class Flag {

    public String name = "";
    public List<Episode> episodes = new ArrayList<>();

    public Flag(String name) {
        this.name = name;
    }
}
