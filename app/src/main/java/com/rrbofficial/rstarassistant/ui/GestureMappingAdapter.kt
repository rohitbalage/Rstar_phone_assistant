package com.rrbofficial.rstarassistant.ui

import android.content.Intent
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.AdapterView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rrbofficial.rstarassistant.action.ActionType
import com.rrbofficial.rstarassistant.data.GestureBinding
import com.rrbofficial.rstarassistant.data.GestureRepository
import com.rrbofficial.rstarassistant.databinding.ItemGestureMappingBinding
import com.rrbofficial.rstarassistant.gesture.GestureType

class GestureMappingAdapter(private val activity: AppCompatActivity, private val repository: GestureRepository) {
    fun populate(container: LinearLayout) {
        val pm = activity.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .distinctBy { it.activityInfo.packageName }.sortedBy { it.loadLabel(pm).toString().lowercase() }
        GestureType.entries.forEach { gesture ->
            val b = ItemGestureMappingBinding.inflate(LayoutInflater.from(activity), container, false)
            b.gestureName.text = gesture.title
            b.actionSpinner.adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, ActionType.entries)
            fun render() {
                val saved = repository.get(gesture)
                b.actionSpinner.setSelection(saved.action.ordinal)
                b.chooseAppButton.isEnabled = saved.action == ActionType.OPEN_APP
                b.chooseAppButton.text = apps.firstOrNull { it.activityInfo.packageName == saved.packageName }?.loadLabel(pm) ?: "Choose app"
            }
            render()
            b.actionSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    val action = ActionType.entries[position]
                    val old = repository.get(gesture)
                    repository.save(gesture, GestureBinding(action, old.packageName))
                    b.chooseAppButton.isEnabled = action == ActionType.OPEN_APP
                }
            }
            b.chooseAppButton.setOnClickListener {
                MaterialAlertDialogBuilder(activity).setTitle("Choose app")
                    .setItems(apps.map { it.loadLabel(pm).toString() }.toTypedArray()) { _, index ->
                        repository.save(gesture, GestureBinding(ActionType.OPEN_APP, apps[index].activityInfo.packageName)); render()
                    }.setNegativeButton("Cancel", null).show()
            }
            container.addView(b.root)
        }
    }
}
