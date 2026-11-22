import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useAuthStore } from "../authStore";
import { testLoginApi } from "./testLoginApi";
import type { TestCorp, TestPage, TestUser } from "./testLoginModel";

export function useTestLogin() {
  const navigate = useNavigate();
  const [corp, setCorp] = useState<TestCorp | null>(null);
  const [corpName, setCorpName] = useState("");
  const [domain, setDomain] = useState("");
  const [name, setName] = useState("");
  const [department, setDepartment] = useState("");
  const [corps, setCorps] = useState<TestPage<TestCorp> | null>(null);
  const [users, setUsers] = useState<TestPage<TestUser> | null>(null);
  const [corpPage, setCorpPage] = useState(0);
  const [userPage, setUserPage] = useState(0);
  const [corpFilter, setCorpFilter] = useState({ name: "", domain: "" });
  const [userFilter, setUserFilter] = useState({ name: "", department: "" });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  const findCorps = useCallback(async (page: number, search = false) => {
    setBusy(true);
    setError("");
    const filter = search ? { name: corpName, domain } : corpFilter;
    try {
      const result = await testLoginApi.corps(filter.name, filter.domain, page);
      setCorps(result);
      setCorpPage(result.page);
      if (search) setCorpFilter(filter);
    } catch (e) {
      setError(e instanceof Error ? e.message : "기관 조회에 실패했습니다.");
    } finally {
      setBusy(false);
    }
  }, [corpName, domain, corpFilter]);

  useEffect(() => {
    let active = true;
    setBusy(true);
    void testLoginApi.corps("", "", 0).then((result) => {
      if (active) setCorps(result);
    }).catch((e: unknown) => {
      if (active) setError(e instanceof Error ? e.message : "기관 조회에 실패했습니다.");
    }).finally(() => {
      if (active) setBusy(false);
    });
    return () => { active = false; };
  }, []);

  const findUsers = async (page: number, search = false) => {
    setBusy(true);
    setError("");
    const filter = search ? { name, department } : userFilter;
    try {
      const result = await testLoginApi.users(filter.name, filter.department, page);
      setUsers(result);
      setUserPage(result.page);
      if (search) setUserFilter(filter);
    } catch (e) {
      setError(e instanceof Error ? e.message : "사용자 조회에 실패했습니다.");
    } finally {
      setBusy(false);
    }
  };

  const selectCorp = async (selected: TestCorp) => {
    setBusy(true);
    setError("");
    try {
      await testLoginApi.selectScope(selected);
      useAuthStore.getState().clearAuth();
      setCorp(selected);
      setName("");
      setDepartment("");
      setUserPage(0);
      setUserFilter({ name: "", department: "" });
      setUsers(null);
      setUsers(await testLoginApi.users("", "", 0));
    } catch (e) {
      setError(e instanceof Error ? e.message : "사업장 선택에 실패했습니다.");
    } finally {
      setBusy(false);
    }
  };

  const login = async (user: TestUser) => {
    setBusy(true);
    setError("");
    try {
      const result = await testLoginApi.login(user.userId);
      useAuthStore.getState().setAuth({
        userId: result.userId,
        userName: result.username,
        username: result.username,
        roles: result.roles ?? [],
        permissions: result.permissions ?? {},
        serviceAccess: result.serviceAccess,
      });
      navigate("/", { replace: true });
    } catch (e) {
      setError(e instanceof Error ? e.message : "테스트 로그인에 실패했습니다.");
    } finally {
      setBusy(false);
    }
  };

  return {
    corp, corpName, domain, name, department, corps, users, corpPage, userPage, busy, error,
    setCorp, setCorpName, setDomain, setName, setDepartment, findCorps, findUsers, selectCorp, login,
    skip: () => navigate("/", { replace: true }),
  };
}
