package com.example.wellaware_the_app

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.cardview.widget.CardView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import android.graphics.Color

data class MedicalDocument(
    val id: Long = 0,
    val uriString: String,
    val type: String,
    val timestamp: Long = System.currentTimeMillis()
)

class MedicalAdapterActivity(
    private val documents: MutableList<MedicalDocument>,
    private val onItemClick: (MedicalDocument) -> Unit
) : RecyclerView.Adapter<MedicalAdapterActivity.DocumentViewHolder>() {

    class DocumentViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        // These IDs are now defined in item_document_square.xml
        val cardView: CardView = view.findViewById(R.id.card_document_square)
        val imageView: ImageView = view.findViewById(R.id.iv_document_thumbnail)
        val tvDocumentLabel: TextView = view.findViewById(R.id.tv_document_label) // FIX: Reference resolved
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DocumentViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_document_square, parent, false)
        return DocumentViewHolder(view)
    }

    override fun onBindViewHolder(holder: DocumentViewHolder, position: Int) {
        val document = documents[position]

        // 1. Set Document Label
        holder.tvDocumentLabel.text = document.type

        // 2. Load Image/Handle Placeholder
        if (document.type == "Image" && document.uriString.isNotEmpty()) {
            val uri = Uri.parse(document.uriString)

            holder.imageView.scaleType = ImageView.ScaleType.CENTER_CROP
            holder.imageView.setBackgroundColor(Color.TRANSPARENT)

            // Load image preview using Glide
            Glide.with(holder.itemView.context)
                .load(uri)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .into(holder.imageView)

        } else {
            // For PDF/other documents: use a gray background placeholder instead of missing drawables
            Glide.with(holder.itemView.context).clear(holder.imageView)
            holder.imageView.setImageDrawable(null)

            // Set a distinct background color for non-image documents
            holder.imageView.setBackgroundColor(Color.parseColor("#808080")) // Darker gray
            holder.imageView.scaleType = ImageView.ScaleType.CENTER_INSIDE
        }

        // 3. Set the click listener
        holder.itemView.setOnClickListener {
            onItemClick(document)
        }
    }

    override fun getItemCount() = documents.size

    fun updateDocuments(newDocuments: List<MedicalDocument>) {
        documents.clear()
        documents.addAll(newDocuments)
        notifyDataSetChanged()
    }
}