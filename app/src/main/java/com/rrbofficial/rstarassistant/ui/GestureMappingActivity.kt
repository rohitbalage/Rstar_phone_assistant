package com.rrbofficial.rstarassistant.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.rrbofficial.rstarassistant.databinding.ActivityGestureMappingBinding
import com.rrbofficial.rstarassistant.data.GestureRepository

class GestureMappingActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val b = ActivityGestureMappingBinding.inflate(layoutInflater)
        setContentView(b.root); applyRstarInsets(b.root)
        b.toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
        b.toolbar.setNavigationOnClickListener { finish() }
        GestureMappingAdapter(this, GestureRepository(this)).populate(b.mappingContainer)
    }
}
