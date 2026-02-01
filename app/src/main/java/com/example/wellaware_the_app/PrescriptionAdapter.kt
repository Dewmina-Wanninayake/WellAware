package com.example.wellaware_the_app

import android.content.res.ColorStateList
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
// Note: R and Prescription are already imported

class PrescriptionAdapter(private val prescriptions: MutableList<Prescription>) :
    RecyclerView.Adapter<PrescriptionAdapter.PrescriptionViewHolder>() {

    class PrescriptionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMedicineName: TextView = view.findViewById(R.id.tv_item_medicine_name)
        val tvDosage: TextView = view.findViewById(R.id.tv_item_dosage)
        val tvFrequency: TextView = view.findViewById(R.id.tv_item_frequency)
        val llCheckboxContainer: LinearLayout = view.findViewById(R.id.ll_checkbox_container)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PrescriptionViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_prescription, parent, false)
        return PrescriptionViewHolder(view)
    }

    override fun onBindViewHolder(holder: PrescriptionViewHolder, position: Int) {
        val prescription = prescriptions[position]
        holder.tvMedicineName.text = prescription.name
        holder.tvDosage.text = "Dosage: ${prescription.dosage}"
        holder.tvFrequency.text = "Frequency: ${prescription.frequency}"

        // The position is needed for update callbacks, so we pass it along
        setupCheckboxes(holder.llCheckboxContainer, prescription, position)
    }

    override fun getItemCount() = prescriptions.size

    fun addPrescription(prescription: Prescription) {
        prescriptions.add(prescription)
        notifyItemInserted(prescriptions.size - 1)
    }


    private fun setupCheckboxes(container: LinearLayout, prescription: Prescription, itemPosition: Int) {
        container.removeAllViews()

        val context = container.context

        // Use safe access to get the list size, defaulting to 0
        val timesPerDay = prescription.completionStatus?.size ?: 0

        // Fetch the Tertiary color
        val tertiaryColor = ContextCompat.getColor(context, R.color.Tertiary)
        val colorStateList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ColorStateList.valueOf(tertiaryColor)
        } else {
            null
        }

        for (i in 0 until timesPerDay) {
            val checkBox = CheckBox(context)

            checkBox.text = "" // No numbering
            checkBox.setTextColor(tertiaryColor)
            if (colorStateList != null) {
                checkBox.buttonTintList = colorStateList // Set tint for the checkbox button
            }

            // Set layout parameters
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            checkBox.layoutParams = params


            checkBox.isChecked = prescription.completionStatus?.get(i) ?: false


            checkBox.setOnCheckedChangeListener { _, isChecked ->
                // 1. Update the underlying data model
                prescription.completionStatus?.set(i, isChecked)

                // 2. Notify the host Activity to save all data and update MainActivity progress
                if (context is PrescriptionActivity) {
                    context.onPrescriptionStatusChanged()
                }


            }

            container.addView(checkBox)
        }
    }
}