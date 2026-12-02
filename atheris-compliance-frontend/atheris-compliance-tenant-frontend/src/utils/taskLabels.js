const TASK_TYPE_LABEL = {
  RETURN_START_READY: 'Start filing',
  RETURN_DUE_SOON: 'Filing due soon',
  RETURN_OVERDUE: 'Filing overdue',
  RETURN_ESCALATED: 'Escalated filing',
  RETURN_DATA_REVIEW: 'Review filing data',
  RETURN_REPORT_REVIEW: 'Review drafted report',
  RETURN_SUBMIT: 'Record submission',
  RETURN_RESUBMIT: 'Resubmit filing',
  CONTROL_TEST_DUE: 'Control test due',
  CONTROL_TEST_OVERDUE: 'Control test overdue',
  CONTROL_TEST_ASSIGN: 'Assign tester',
  CONTROL_TEST_AWAITING_REVIEW: 'Review control test',
  CONTROL_TEST_FAILED: 'Control test failed',
  FINDING_OPEN: 'Open finding',
  FINDING_OVERDUE: 'Finding overdue',
  FINDING_DUE_SOON: 'Finding due soon',
  FINDING_UNASSIGNED: 'Assign finding owner',
  FINDING_AWAITING_REVIEW: 'Review remediation',
  FINDING_GAP_UNRESOLVED: 'Resolve gap',
  OBLIGATION_NO_CONTROL: 'Link a control',
};

export function taskTypeLabel(task) {
  if (!task) return '—';
  const type = typeof task === 'string' ? task : task.type;
  if (!type) return (typeof task === 'object' && task.actionLabel) || 'Task';
  return TASK_TYPE_LABEL[type] || (typeof task === 'object' && task.actionLabel) || 'Task';
}
