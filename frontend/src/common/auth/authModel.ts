export interface PermissionEntry {
  programId: string;
  actions?: string[];
  canRead?: boolean;
  canWrite?: boolean;
  canUpdate?: boolean;
  canDelete?: boolean;
  isOpen?: boolean;
}

export type ServiceName = "erp" | "community" | "mypage" | "system";
export type ServiceAccess = Record<ServiceName, boolean>;

export interface UserType {
  userId: string;
  username?: string;
  userName?: string;
  email?: string;
  role?: string;
  roles?: string[];
  permissions?: Record<string, PermissionEntry>;
  serviceAccess?: ServiceAccess;
  createdAt?: string;
  updatedAt?: string;
}

export interface AuthResponse {
  userId: string;
  username: string;
  token?: string;
  expiresIn?: number;
  roles?: string[];
  permissions?: Record<string, PermissionEntry>;
  serviceAccess?: ServiceAccess;
}
