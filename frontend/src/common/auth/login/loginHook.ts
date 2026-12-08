import type { FormEvent } from "react";
import { useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../authHook";
import { useAuthStore } from "../authStore";
import { loginApi } from "./loginApi";
import { termsApi } from "../terms/termsApi";
import type { LoginFeedbackType, LoginLocationState } from "./loginModel";

export function useLogin() {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const locationState = location.state as LoginLocationState;
  const authInvalidated = useAuthStore((state) => state.authInvalidated);

  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [rememberMe, setRememberMe] = useState(false);
  const [feedbackMessage, setFeedbackMessage] = useState(
    authInvalidated
      ? "로그인 상태가 만료되었거나 유효하지 않습니다. 다시 로그인해 주세요."
      : locationState?.registeredMessage ?? "",
  );
  const [feedbackType, setFeedbackType] = useState<LoginFeedbackType>(
    !authInvalidated && locationState?.registeredMessage ? "success" : "error",
  );
  const [isSubmitting, setIsSubmitting] = useState(false);
  const submittingRef = useRef(false);

  const onSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (submittingRef.current) return;
    setFeedbackMessage("");

    if (!username.trim()) {
      setFeedbackType("error");
      setFeedbackMessage("아이디를 입력해주세요.");
      return;
    }

    if (!password.trim()) {
      setFeedbackType("error");
      setFeedbackMessage("비밀번호를 입력해주세요.");
      return;
    }

    submittingRef.current = true;
    setIsSubmitting(true);

    try {
      const result = await loginApi.login({ username, password, rememberMe });

      login(
        {
          userId: result.userId,
          userName: result.username,
          username: result.username,
          roles: result.roles ?? [],
          permissions: result.permissions ?? {},
          serviceAccess: result.serviceAccess,
        },
        result.token ?? null,
      );

      const nextPath = locationState?.from ?? "/";
      let requiresReconsent = true;
      try {
        requiresReconsent = (await termsApi.status()).requiresReconsent;
      } catch {
        // The consent page retries and displays status errors without discarding the login.
      }
      navigate(requiresReconsent ? "/auth/terms/reconsent" : nextPath, {
        replace: true, state: requiresReconsent ? { from: nextPath } : undefined,
      });
    } catch (error) {
      setFeedbackType("error");
      setFeedbackMessage(
        error instanceof Error
          ? error.message
          : "아이디 또는 비밀번호를 확인해 주세요.",
      );
    } finally {
      submittingRef.current = false;
      setIsSubmitting(false);
    }
  };

  return {
    username,
    password,
    rememberMe,
    feedbackMessage,
    feedbackType,
    isSubmitting,
    setUsername,
    setPassword,
    setRememberMe,
    onSubmit,
  };
}
