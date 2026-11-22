import type { AuthResponse } from "../authModel";

export type TestCorp = {
  tenantId: string;
  branchId: string;
  corpName: string;
  domainName: string | null;
};

export type TestUser = {
  userId: string;
  userName: string;
  department: string | null;
  accountState: "active" | "inactive" | "locked" | "deleted";
  selectable: boolean;
};

export type TestPage<T> = { items: T[]; totalCount: number; page: number; pageSize: number; hasMore: boolean };
export type TestLoginResponse = AuthResponse;
