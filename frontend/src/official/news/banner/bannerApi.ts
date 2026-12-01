/**
 * File Name   : bannerApi
 * Description : 배너 관리 API
 */
import { withCsrfHeaders } from '../../../common/api/api.client';
import { BANNER_API_BASE_PATH } from './bannerModel';
import type { BannerDto, BannerRequest } from './bannerModel';

export const bannerApi = {
  getList: async (boardType: string): Promise<BannerDto[]> => {
    const response = await fetch(`/api${BANNER_API_BASE_PATH}?boardType=${boardType}`);
    const payload = await response.json();
    if (!payload.success) throw new Error(payload.message);
    return payload.data;
  },

  getDetail: async (rqstNo: string): Promise<BannerDto> => {
    const response = await fetch(`/api${BANNER_API_BASE_PATH}/detail/${rqstNo}`);
    const payload = await response.json();
    if (!payload.success) throw new Error(payload.message);
    return payload.data;
  },

  save: async (request: BannerRequest): Promise<void> => {
    const response = await fetch(`/api${BANNER_API_BASE_PATH}/write`, {
      method: 'POST',
      headers: await withCsrfHeaders({ 'Content-Type': 'application/json' }),
      body: JSON.stringify(request),
    });
    const payload = await response.json();
    if (!payload.success) throw new Error(payload.message);
  },

  remove: async (rqstNo: string): Promise<void> => {
    const response = await fetch(`/api${BANNER_API_BASE_PATH}/delete/${rqstNo}`, {
      method: 'DELETE',
      headers: await withCsrfHeaders(),
    });
    const payload = await response.json();
    if (!payload.success) throw new Error(payload.message);
  },
};
