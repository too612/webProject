import client from "../../../common/api/api.client";
import { getApiErrorMessage } from "../../../common/api/apiError";
import type { ApiResponse } from "../../../common/api/api.types";
import type { ServiceGroupContent } from "./serviceGroupModel";

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function hasOptionalString(
  value: Record<string, unknown>,
  key: string,
): boolean {
  return value[key] == null || typeof value[key] === "string";
}

/**
 * 봉사팀 구성원 한 명의 필수 값을 확인한다.
 */
function isServiceMember(
  value: unknown,
): value is ServiceGroupContent["groups"][number]["members"][number] {
  if (!isRecord(value)) return false;
  const candidate = value as Partial<
    ServiceGroupContent["groups"][number]["members"][number]
  >;
  return (
    typeof candidate.name === "string" &&
    typeof candidate.role === "string" &&
    (candidate.summary == null || typeof candidate.summary === "string")
  );
}

/**
 * 봉사팀 한 팀의 제목·소개와 구성원 목록을 확인한다.
 */
function isServiceGroup(
  value: unknown,
): value is ServiceGroupContent["groups"][number] {
  if (!isRecord(value)) return false;
  const candidate = value as Partial<ServiceGroupContent["groups"][number]>;
  return (
    hasOptionalString(value, "deptCode") &&
    typeof candidate.title === "string" &&
    typeof candidate.description === "string" &&
    hasOptionalString(value, "imageUrl") &&
    (candidate.imageUrls == null ||
      (Array.isArray(candidate.imageUrls) &&
        candidate.imageUrls.every((url) => typeof url === "string" && url.trim().length > 0))) &&
    hasOptionalString(value, "leaderName") &&
    hasOptionalString(value, "leaderRole") &&
    hasOptionalString(value, "pastorName") &&
    hasOptionalString(value, "elderName") &&
    Array.isArray(candidate.members) &&
    candidate.members.every((member) => isServiceMember(member))
  );
}

/**
 * 응답이 화면에서 사용하는 섬기는공동체 구조인지 확인한다.
 */
function isServiceGroupContent(value: unknown): value is ServiceGroupContent {
  if (!isRecord(value)) return false;
  const candidate = value as Partial<ServiceGroupContent>;
  return (
    typeof candidate.headline === "string" &&
    typeof candidate.summary === "string" &&
    hasOptionalString(value, "parentDepartmentName") &&
    hasOptionalString(value, "parentDepartmentLeader") &&
    hasOptionalString(value, "parentDepartmentLeaderRole") &&
    hasOptionalString(value, "parentDepartmentDescription") &&
    Array.isArray(candidate.groups) &&
    candidate.groups.every((group) => isServiceGroup(group))
  );
}

export const serviceGroupApi = {
  /**
   * 섬기는공동체 화면에 표시할 내용을 조회한다.
   * 미등록(null)과 형식 오류를 구분해 빈 화면으로 감추지 않는다.
   */
  async getServiceGroupContent(): Promise<ServiceGroupContent | null> {
    try {
      const response = await client.get<ApiResponse<unknown>>(
        "/official/training/servicegroup",
      );
      checkResponse(response.data, "섬기는공동체 조회에 실패했습니다.");
      const payload = response.data.data;
      if (payload == null) return null;
      if (!isServiceGroupContent(payload)) {
        throw new Error("섬기는공동체 응답 형식이 올바르지 않습니다.");
      }
      return payload;
    } catch (error) {
      throw new Error(
        getApiErrorMessage(error, "섬기는공동체 조회 중 오류가 발생했습니다."),
      );
    }
  },
};

/**
 * HTTP 응답이 정상이어도 업무 응답이 실패이면 화면에서 처리하도록 오류를 전달한다.
 */
function checkResponse(
  response: ApiResponse<unknown>,
  fallbackMessage: string,
): void {
  if (response?.success === true) return;
  const message =
    typeof response?.message === "string" ? response.message.trim() : "";
  throw new Error(message || fallbackMessage);
}
