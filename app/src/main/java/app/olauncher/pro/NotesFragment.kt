package app.olauncher.pro

import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.olauncher.R
import app.olauncher.databinding.FragmentNotesBinding
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.hideKeyboard
import app.olauncher.ui.BaseFragment

/**
 * Built-in minimal notes & tasks screen stored locally in [ProPrefs].
 */
class NotesFragment : BaseFragment() {

    private var _binding: FragmentNotesBinding? = null
    private val binding get() = _binding!!
    private lateinit var proPrefs: ProPrefs
    private lateinit var adapter: TasksAdapter
    private var tasks: MutableList<ProPrefs.Task> = mutableListOf()
    private var showingTasks = true

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentNotesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        proPrefs = ProPrefs(requireContext())
        tasks = proPrefs.tasks.toMutableList()

        ProFonts.apply(
            requireContext(),
            binding.tabTasks,
            binding.tabNotes,
            binding.clearDone,
            binding.taskInput,
            binding.addTaskBtn,
            binding.emptyTasks,
            binding.notesEditText,
        )

        adapter = TasksAdapter(
            items = tasks,
            onToggle = { task ->
                val idx = tasks.indexOfFirst { it.id == task.id }
                if (idx >= 0) {
                    tasks[idx] = task.copy(done = !task.done)
                    saveTasks()
                }
            },
            onDelete = { task ->
                tasks.removeAll { it.id == task.id }
                saveTasks()
            }
        )
        binding.tasksRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.tasksRecycler.adapter = adapter
        binding.tasksRecycler.itemAnimator = null

        binding.notesEditText.setText(proPrefs.notesText)
        binding.notesEditText.doAfterTextChanged {
            proPrefs.notesText = it?.toString() ?: ""
        }

        binding.notesClose.setOnClickListener {
            binding.taskInput.hideKeyboard()
            binding.notesEditText.hideKeyboard()
            findNavController().popBackStack()
        }
        binding.tabTasks.setOnClickListener { selectTab(true) }
        binding.tabNotes.setOnClickListener { selectTab(false) }
        binding.addTaskBtn.setOnClickListener { addTask() }
        binding.taskInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addTask()
                true
            } else false
        }
        binding.clearDone.setOnClickListener {
            if (tasks.removeAll { it.done }) saveTasks()
        }

        selectTab(true)
        updateEmptyState()
    }

    private fun selectTab(tasksTab: Boolean) {
        showingTasks = tasksTab
        binding.tasksContainer.isVisible = tasksTab
        binding.notesEditText.isVisible = !tasksTab
        binding.clearDone.isVisible = tasksTab
        binding.tabTasks.alpha = if (tasksTab) 1f else 0.45f
        binding.tabNotes.alpha = if (tasksTab) 0.45f else 1f
        if (!tasksTab) binding.taskInput.hideKeyboard()
    }

    private fun addTask() {
        val text = binding.taskInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        tasks.add(0, ProPrefs.Task(id = System.nanoTime(), text = text, done = false))
        binding.taskInput.setText("")
        saveTasks()
    }

    private fun saveTasks() {
        proPrefs.tasks = tasks
        adapter.notifyDataSetChanged()
        updateEmptyState()
    }

    private fun updateEmptyState() {
        binding.emptyTasks.isVisible = tasks.isEmpty()
        binding.clearDone.alpha = if (tasks.any { it.done }) 1f else 0.35f
    }

    override fun onPause() {
        super.onPause()
        _binding?.notesEditText?.text?.toString()?.let { proPrefs.notesText = it }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class TasksAdapter(
        private val items: List<ProPrefs.Task>,
        private val onToggle: (ProPrefs.Task) -> Unit,
        private val onDelete: (ProPrefs.Task) -> Unit,
    ) : RecyclerView.Adapter<TasksAdapter.VH>() {

        class VH(val row: LinearLayout, val check: CheckBox, val label: TextView, val delete: TextView) :
            RecyclerView.ViewHolder(row)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val density = ctx.resources.displayMetrics.density
            fun dp(v: Int) = (v * density).toInt()
            val primary = ctx.getColorFromAttr(R.attr.primaryColor)
            val check = CheckBox(ctx).apply {
                buttonTintList = android.content.res.ColorStateList.valueOf(primary)
            }
            val label = TextView(ctx).apply {
                setTextColor(primary)
                textSize = 18f
                setPadding(dp(8), dp(10), dp(8), dp(10))
                ProFonts.apply(ctx, this)
            }
            val delete = TextView(ctx).apply {
                text = "×"
                setTextColor(primary)
                alpha = 0.6f
                textSize = 22f
                setPadding(dp(12), dp(6), dp(12), dp(6))
            }
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(4) }
                setPadding(dp(6), dp(2), dp(4), dp(2))
                addView(check)
                addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(delete)
            }
            return VH(row, check, label, delete)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val task = items[position]
            holder.check.setOnCheckedChangeListener(null)
            holder.check.isChecked = task.done
            holder.label.text = task.text
            holder.label.paintFlags = if (task.done) {
                holder.label.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                holder.label.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            holder.label.alpha = if (task.done) 0.5f else 1f
            holder.check.setOnCheckedChangeListener { _, _ -> onToggle(task) }
            holder.label.setOnClickListener { onToggle(task) }
            holder.delete.setOnClickListener { onDelete(task) }
        }

        override fun getItemCount(): Int = items.size
    }
}
