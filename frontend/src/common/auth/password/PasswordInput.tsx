import { useState, type ComponentProps } from "react";
import { Eye, EyeOff } from "lucide-react";
import { Input } from "../../ui";

export function PasswordInput({ visibilityLabel = "비밀번호", ...props }:
  Omit<ComponentProps<typeof Input>, "type"> & { visibilityLabel?: string }) {
  const [visible, setVisible] = useState(false);
  return <div className="relative">
    <Input {...props} type={visible ? "text" : "password"} className={`${props.className ?? ""} pr-12`} />
    <button type="button" onClick={() => setVisible((value) => !value)}
      aria-label={`${visibilityLabel} ${visible ? "숨기기" : "표시"}`}
      aria-pressed={visible}
      className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-slate-500 hover:text-slate-800">
      {visible ? <EyeOff aria-hidden="true" size={18} /> : <Eye aria-hidden="true" size={18} />}
    </button>
  </div>;
}

export function PasswordChecklist({ value }: { value: string }) {
  if (!value) return null;
  const rules = [
    { label: "영문 1개 이상", passed: /[A-Za-z]/.test(value) },
    { label: "숫자 1개 이상", passed: /\d/.test(value) },
    { label: "영문·숫자가 아닌 문자 1개 이상 (예: !@#$%^~+-_)", passed: /[^A-Za-z\d]/.test(value) },
    { label: "8~20자", passed: value.length >= 8 && value.length <= 20 },
  ];
  return <ul className="space-y-1 rounded border border-slate-200 bg-slate-50 p-3 text-xs" aria-label="비밀번호 조건">
    {rules.map(({ label, passed }) => <li key={label} className={passed ? "text-green-700" : "text-red-600"}>
      <span aria-hidden="true">{passed ? "✓" : "✕"}</span>{" "}
      <span className="sr-only">{passed ? "충족: " : "미충족: "}</span>{label}
    </li>)}
  </ul>;
}
