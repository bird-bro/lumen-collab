import { Select } from 'antd'
import type { ScopeDeviceOption } from './report-contracts'

/** The signature-strip 镜号 select; blank = no data, not a placeholder word. */
export function ScopeDevicePicker({
  devices,
  value,
  disabled,
  onChange,
}: {
  devices: ScopeDeviceOption[]
  value: number | null
  disabled?: boolean
  onChange: (deviceId: number | null) => void
}) {
  return (
    <Select<number>
      aria-label="镜号"
      className="mini-select"
      size="small"
      allowClear
      showSearch
      optionFilterProp="label"
      value={value ?? undefined}
      disabled={disabled}
      placeholder=""
      options={devices.map((device) => ({ value: device.id, label: device.label }))}
      onChange={(deviceId) => onChange(deviceId ?? null)}
    />
  )
}
