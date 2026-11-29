package com.moyi.sitepack;

import android.app.Activity;
import android.os.Bundle;

/** 仅用于让宿主发现插件包，不做任何界面。 */
public class StubActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        finish();
    }
}
