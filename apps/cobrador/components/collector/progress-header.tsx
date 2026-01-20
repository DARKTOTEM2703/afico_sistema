export function ProgressHeader() {
  const collected = 1500
  const goal = 5000
  const percentage = (collected / goal) * 100

  return (
    <div className="bg-white rounded-lg border border-gray-200 shadow-sm p-4">
      <div className="mb-4">
        <p className="text-xs text-gray-500 mb-1">Collected Today</p>
        <p className="text-4xl font-bold text-emerald-500">${collected.toLocaleString()}</p>
      </div>

      <div className="mb-4">
        <p className="text-xs text-gray-400">Goal: ${goal.toLocaleString()}</p>
      </div>

      {/* Progress Bar */}
      <div className="w-full bg-gray-200 rounded-full h-2 overflow-hidden">
        <div
          className="bg-emerald-500 h-full rounded-full transition-all duration-300"
          style={{ width: `${percentage}%` }}
        />
      </div>
    </div>
  )
}
