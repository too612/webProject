import client from "../../common/api/api.client";
import { getApiErrorMessage } from "../../common/api/apiError";
import type { ApiResponse } from "../../common/api/api.types";

export type NextgenDepartment = {
  departmentName: string;
  leaderName: string | null;
  studentCount: number;
};

export async function getNextgenDepartment(
  page: "school" | "youth",
): Promise<NextgenDepartment | null> {
  try {
    const response = await client.get<ApiResponse<unknown>>(`/official/nextgen/${page}/department`);
    if (response.data?.success !== true) {
      throw new Error(response.data?.message?.trim() || "부서 정보 조회에 실패했습니다.");
    }
    const data = response.data.data;
    if (data === null) return null;
    if (!data || typeof data !== "object") throw new Error("부서 정보 응답 형식이 올바르지 않습니다.");
    const department = data as Partial<NextgenDepartment>;
    if (typeof department.departmentName !== "string" || !department.departmentName.trim()
      || (department.leaderName !== null && typeof department.leaderName !== "string")
      || typeof department.studentCount !== "number" || !Number.isSafeInteger(department.studentCount)
      || department.studentCount < 0) {
      throw new Error("부서 정보 응답 형식이 올바르지 않습니다.");
    }
    return {
      departmentName: department.departmentName,
      leaderName: department.leaderName,
      studentCount: department.studentCount,
    };
  } catch (error) {
    throw new Error(getApiErrorMessage(error, "부서 정보 조회 중 오류가 발생했습니다."));
  }
}
