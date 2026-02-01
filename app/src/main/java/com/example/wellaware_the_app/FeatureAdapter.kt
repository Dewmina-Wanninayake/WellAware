package com.example.wellaware_the_app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.wellaware_the_app.AppFeature

class FeatureAdapter(
    // Change to mutable list (var) to allow updating
    private var features: List<AppFeature>,
    private val onItemClicked: (AppFeature) -> Unit
) : RecyclerView.Adapter<FeatureAdapter.FeatureViewHolder>() {

    class FeatureViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nameTextView: TextView = view.findViewById(R.id.tv_feature_name)
        val iconImageView: ImageView = view.findViewById(R.id.iv_feature_icon)
        val progressBar: ProgressBar = view.findViewById(R.id.pb_feature_progress)
        val container: View = view.findViewById(R.id.feature_container)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeatureViewHolder {
        // Assuming the list item layout is list_item_feature
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.list_item_feature, parent, false)
        return FeatureViewHolder(view)
    }

    override fun onBindViewHolder(holder: FeatureViewHolder, position: Int) {
        val feature = features[position]
        holder.nameTextView.text = feature.name
        holder.iconImageView.setImageResource(feature.iconResId)

        // Set the actual progress from the feature data model
        holder.progressBar.progress = feature.progress

        // Attach the click listener
        holder.container.setOnClickListener {
            onItemClicked(feature)
        }
    }

    override fun getItemCount() = features.size


    fun updatePrescriptionProgress(newProgress: Int) {
        // Find the "Prescriptions" feature
        val prescriptionIndex = features.indexOfFirst { it.name == "Prescriptions" }
        if (prescriptionIndex != -1) {
            // Update the progress in the list
            (features as MutableList<AppFeature>)[prescriptionIndex].progress = newProgress
            // Notify the adapter to redraw only that item for efficiency
            notifyItemChanged(prescriptionIndex)
        }
    }


    fun updateFitnessProgress(newProgress: Int) {
        // Find the "Fitness" feature
        val fitnessIndex = features.indexOfFirst { it.name == "Fitness" }
        if (fitnessIndex != -1) {
            // Update the progress in the list
            (features as MutableList<AppFeature>)[fitnessIndex].progress = newProgress
            // Notify the adapter to redraw only that item for efficiency
            notifyItemChanged(fitnessIndex)
        }
    }

    // Existing method to update the Sleep feature progress
    fun updateSleepProgress(newProgress: Int) {
        val sleepIndex = features.indexOfFirst { it.name == "Sleep" }
        if (sleepIndex != -1) {
            (features as MutableList<AppFeature>)[sleepIndex].progress = newProgress
            notifyItemChanged(sleepIndex)
        }
    }

    // Existing method to update the Eye Care feature progress
    fun updateEyeCareProgress(newProgress: Int) {
        val eyeCareIndex = features.indexOfFirst { it.name == "Eye Care" }
        if (eyeCareIndex != -1) {
            (features as MutableList<AppFeature>)[eyeCareIndex].progress = newProgress
            notifyItemChanged(eyeCareIndex)
        }
    }

    // Existing method to update the activity calendar feature progress
    fun updateActivityProgress(newProgress: Int) {
        val activityIndex = features.indexOfFirst { it.name == "Activity Calendar" }
        if (activityIndex != -1) {
            (features as MutableList<AppFeature>)[activityIndex].progress = newProgress
            notifyItemChanged(activityIndex)
        }
    }

    // Existing method to update the water feature progress
    fun updateWaterProgress(newProgress: Int) {
        val waterIndex = features.indexOfFirst { it.name == "Water Consumption" }
        if (waterIndex != -1) {
            (features as MutableList<AppFeature>)[waterIndex].progress = newProgress
            notifyItemChanged(waterIndex)
        }
    }
}