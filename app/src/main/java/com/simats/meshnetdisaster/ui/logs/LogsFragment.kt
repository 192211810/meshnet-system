package com.simats.meshnetdisaster.ui.logs

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.simats.meshnetdisaster.R
import com.simats.meshnetdisaster.data.db.DatabaseProvider
import com.simats.meshnetdisaster.data.repo.LogRepository
import kotlinx.coroutines.launch

class LogsFragment : Fragment(R.layout.fragment_logs) {

    private lateinit var repo: LogRepository
    private val adapter = LogsAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val db = DatabaseProvider.get(requireContext())
        repo = LogRepository(db.logDao())

        val rv = view.findViewById<RecyclerView>(R.id.rvLogs)
        val tvEmpty = view.findViewById<TextView>(R.id.tvLogsEmpty)
        val btnClear = view.findViewById<MaterialButton>(R.id.btnClearLogs)
        val btnDemo = view.findViewById<MaterialButton>(R.id.btnAddDemoLog)

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repo.observeLatest(limit = 300).collect { list ->
                    adapter.submitList(list)
                    tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                }
            }
        }

        btnClear.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                repo.clearAll()
                Toast.makeText(requireContext(), "Logs cleared", Toast.LENGTH_SHORT).show()
            }
        }

        btnDemo.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                repo.add(
                    level = "INFO",
                    tag = "UI",
                    message = "Demo log added from Logs screen"
                )
                Toast.makeText(requireContext(), "Added demo log", Toast.LENGTH_SHORT).show()
            }
        }
    }
}