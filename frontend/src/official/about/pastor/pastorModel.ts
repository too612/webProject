/**
 * File Name   : pastorModel
 * Description : 목회자소개 도메인 타입/요청 모델 정의
 */

import type { AttachmentFile } from "../../../common/attachment/attachmentModel";

/****************************************************************************************************
 * type method (도메인 타입, 요청/응답 계약)
 ****************************************************************************************************/

export type PastorDisplayMode = "single-image" | "split-editor-image";

export type PastorInfo = {
  tenantId: number;
  branchId: number;
  corpName: string;
  businessRegistrationNumber: string;
  chiefName: string;
  displayMode?: PastorDisplayMode;
  phoneNumber?: string;
  postalCode?: string;
  addressLine1?: string;
  addressLine2?: string;
  introduction?: string;
  updatedAt?: string;
  fileList?: AttachmentFile[];
};

export type PastorForm = {
  corpName: string;
  businessRegistrationNumber: string;
  chiefName: string;
  displayMode: PastorDisplayMode;
  phoneNumber?: string;
  postalCode?: string;
  addressLine1?: string;
  addressLine2?: string;
  introduction: string;
};

export type PastorRequest = {
  corpName: string;
  businessRegistrationNumber: string;
  chiefName: string;
  displayMode?: PastorDisplayMode;
  phoneNumber?: string;
  postalCode?: string;
  addressLine1?: string;
  addressLine2?: string;
  introduction?: string;
  deletedFileIds?: Array<string | number>;
  attachmentMaxFiles?: number;
};

/****************************************************************************************************
 * config/constant method (비DB 기본값, 타입가드, 페이지 표시 콘텐츠)
 ****************************************************************************************************/

export const DEFAULT_DISPLAY_MODE: PastorDisplayMode = "split-editor-image";

/**
 * 값이 화면에서 지원하는 노출 방식인지 확인한다.
 * @param value 조회 응답 또는 폼에서 받은 노출 방식
 */
export const isDisplayMode = (value?: string): value is PastorDisplayMode =>
  value === "single-image" || value === "split-editor-image";

/**
 * 노출 방식이 누락되거나 지원하지 않는 값이면 기본 노출 방식으로 보정한다.
 * @param value 조회 응답 또는 폼에서 받은 노출 방식
 */
export const resolveDisplayMode = (value?: string): PastorDisplayMode => {
  if (isDisplayMode(value)) {
    return value;
  }
  return DEFAULT_DISPLAY_MODE;
};

export const INITIAL_FORM: PastorForm = {
  corpName: "기관정보",
  businessRegistrationNumber: "-",
  chiefName: "담임목사",
  displayMode: DEFAULT_DISPLAY_MODE,
  introduction: "",
};

/**
 * 조회 결과를 편집 폼으로 변환한다. 초기 동기화와 편집 취소에 같은 기본값을 사용한다.
 * @param info 조회한 프로필. 미등록 상태이면 초기 폼을 반환한다.
 * @returns 첨부 상태와 감사정보를 제외한 프로필 편집값
 */
export const toForm = (info: PastorInfo | null): PastorForm => {
  if (!info) {
    return INITIAL_FORM;
  }
  return {
    corpName: info.corpName ?? INITIAL_FORM.corpName,
    businessRegistrationNumber:
      info.businessRegistrationNumber ??
      INITIAL_FORM.businessRegistrationNumber,
    chiefName: info.chiefName ?? INITIAL_FORM.chiefName,
    displayMode: resolveDisplayMode(info.displayMode),
    phoneNumber: info.phoneNumber ?? "",
    postalCode: info.postalCode ?? "",
    addressLine1: info.addressLine1 ?? "",
    addressLine2: info.addressLine2 ?? "",
    introduction: info.introduction ?? "",
  };
};

/**
 * 편집값과 첨부 제한을 저장 요청으로 만들고 기관 필드의 기본값을 보정한다.
 */
export const toSaveRequest = (form: PastorForm, attachmentMaxFiles: number): PastorRequest => {
  const request: PastorRequest = { ...form, attachmentMaxFiles };
  if (!request.corpName?.trim()) {
    request.corpName = INITIAL_FORM.corpName;
  }
  if (!request.businessRegistrationNumber?.trim()) {
    request.businessRegistrationNumber = INITIAL_FORM.businessRegistrationNumber;
  }
  if (!request.chiefName?.trim()) {
    request.chiefName = INITIAL_FORM.chiefName;
  }
  return request;
};
