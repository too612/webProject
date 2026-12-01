import client from '../../../common/api/api.client';
import type { ApiResponse } from '../../../common/api/api.types';
import type { BoardItem as BoardDto, CommentItem as CommentDto } from '../../../common/board/board.types';
import { NOTICE_API_BASE_PATH } from './noticeModel';

type SpringPage<T> = { content: T[]; number: number; size: number; totalElements: number; totalPages: number; first: boolean; last: boolean; };
type BoardViewPayload = { board: BoardDto; comments: CommentDto[]; commentCount: number; };
type BoardListQuery = { page?: number; searchType?: string; keyword?: string; };

const URL_ENCODED_HEADERS = { 'Content-Type': 'application/x-www-form-urlencoded' };
const MULTIPART_HEADERS = { 'Content-Type': 'multipart/form-data' };
const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const noticeApi = {
  async getBoardList(query: BoardListQuery = {}) {
    const response = await client.get<ApiResponse<SpringPage<BoardDto>>>(NOTICE_API_BASE_PATH, { params: { page: query.page ?? 0, searchType: query.searchType, keyword: query.keyword } });
    const pageData = response.data.data;
    return {
      items: pageData?.content ?? [],
      page: pageData?.number ?? 0,
      size: pageData?.size ?? 10,
      totalElements: pageData?.totalElements ?? 0,
      totalPages: pageData?.totalPages ?? 0,
      isFirst: pageData?.first ?? true,
      isLast: pageData?.last ?? true,
    };
  },
  async getBoardView(rqstNo: string) {
    const response = await client.get<ApiResponse<BoardViewPayload>>(`${NOTICE_API_BASE_PATH}/view`, { params: { rqstNo } });
    const viewPayload = response.data.data;
    return { board: viewPayload?.board ?? null, comments: viewPayload?.comments ?? [], commentCount: viewPayload?.commentCount ?? 0 };
  },
  async getWriteForm(rqstNo?: string) {
    const response = await client.get<ApiResponse<BoardDto>>(`${NOTICE_API_BASE_PATH}/write`, { params: rqstNo ? { rqstNo } : undefined });
    return response.data.data ?? null;
  },
  async getReplyForm(parentNo: string) {
    const response = await client.get<ApiResponse<BoardDto>>(`${NOTICE_API_BASE_PATH}/reply`, { params: { parentNo } });
    return response.data.data ?? null;
  },
  async saveComment(data: { boardNo: string; content: string; writer?: string; secret?: string; spoiler?: string; password?: string; parentCommentId?: number }) {
    const formData = new URLSearchParams();
    formData.set('boardNo', data.boardNo);
    formData.set('content', data.content);
    if (data.writer) formData.set('writer', data.writer);
    if (data.secret) formData.set('secret', data.secret);
    if (data.spoiler) formData.set('spoiler', data.spoiler);
    if (data.password) formData.set('password', data.password);
    if (data.parentCommentId != null) formData.set('parentCommentId', String(data.parentCommentId));
    const response = await client.post<ApiResponse<{ boardNo: string }>>(`${NOTICE_API_BASE_PATH}/comment/write`, formData, { headers: URL_ENCODED_HEADERS });
    return response.data;
  },
  async saveBoard(payload: Partial<BoardDto>, files: File[] = []) {
    const formData = new FormData();
    const boardFields = ['title', 'cont', 'rqstId', 'secret', 'password', 'boardType', 'rqstNo', 'parentNo', 'depth', 'orderNo'];
    boardFields.forEach((fieldKey) => {
      const fieldValue = (payload as any)[fieldKey];
      if (fieldValue !== undefined) formData.append(fieldKey, String(fieldValue));
    });
    files.forEach((file) => formData.append('files', file));
    const response = await client.post<ApiResponse<{ basePath?: string; rqstNo?: string }>>(`${NOTICE_API_BASE_PATH}/write`, formData, { headers: MULTIPART_HEADERS });
    return response.data.data ?? null;
  },
  async updateBoard(payload: Partial<BoardDto>, files: File[] = []) {
    const formData = new FormData();
    const boardFields = ['rqstNo', 'title', 'cont', 'rqstId', 'secret', 'password', 'boardType'];
    boardFields.forEach((fieldKey) => {
      const fieldValue = (payload as any)[fieldKey];
      if (fieldValue !== undefined) formData.append(fieldKey, String(fieldValue));
    });
    files.forEach((file) => formData.append('files', file));
    const response = await client.post<ApiResponse<{ rqstNo?: string }>>(`${NOTICE_API_BASE_PATH}/update`, formData, { headers: MULTIPART_HEADERS });
    return response.data.data ?? null;
  },
  async deleteBoard(rqstNo: string) {
    await client.post(`${NOTICE_API_BASE_PATH}/delete`, new URLSearchParams({ rqstNo }), { headers: URL_ENCODED_HEADERS });
  },
  async checkPassword(rqstNo: string, password: string) {
    try {
      const response = await client.post<ApiResponse<BoardViewPayload>>(`${NOTICE_API_BASE_PATH}/view`, new URLSearchParams({ rqstNo, password }), { headers: URL_ENCODED_HEADERS });
      return response.data.success;
    } catch {
      return false;
    }
  },
  async voteComment(commentId: number | string, action: 'like' | 'dislike') {
    const response = await client.post<ApiResponse<{ likes: number; dislikes: number; userVote: string }>>(`${NOTICE_API_BASE_PATH}/comment/vote`, { commentId: String(commentId), action }, { headers: JSON_HEADERS });
    return response.data.data ?? null;
  },
};
