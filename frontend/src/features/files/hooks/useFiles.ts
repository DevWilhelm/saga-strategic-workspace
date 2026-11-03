import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { filesApi } from '../../../api/filesApi';
import type { PageResponse } from '../../../types/common';
import type {
  FileAsset,
  UpdateFileNameDTO,
  UploadFileInput,
  UploadMultipleFilesInput,
} from '../../../types/file';

export interface FileListParams {
  q?: string;
  userId?: string;
  page?: number;
  size?: number;
}

export const fileKeys = {
  all: ['files'] as const,
  list: (params: FileListParams) => ['files', 'list', params] as const,
  my: ['files', 'my'] as const,
  detail: (id: string) => ['files', 'detail', id] as const,
};

export const useFiles = (params: FileListParams = {}) =>
  useQuery<PageResponse<FileAsset>, Error>({
    queryKey: fileKeys.list(params),
    queryFn: () => filesApi.getFiles(params),
    placeholderData: keepPreviousData,
    staleTime: 30 * 1000,
  });

export const useMyFiles = () =>
  useQuery<FileAsset[], Error>({
    queryKey: fileKeys.my,
    queryFn: () => filesApi.getMyFiles(),
    staleTime: 30 * 1000,
  });

export const useUploadFile = () => {
  const queryClient = useQueryClient();
  return useMutation<FileAsset, Error, UploadFileInput | File>({
    mutationFn: (payload) => filesApi.uploadFile(payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: fileKeys.all }),
  });
};

export const useUploadMultipleFiles = () => {
  const queryClient = useQueryClient();
  return useMutation<FileAsset[], Error, UploadMultipleFilesInput | File[]>({
    mutationFn: (payload) => filesApi.uploadMultipleFiles(payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: fileKeys.all }),
  });
};

export const useRenameFile = () => {
  const queryClient = useQueryClient();
  return useMutation<FileAsset, Error, { id: string; payload: UpdateFileNameDTO }>({
    mutationFn: ({ id, payload }) => filesApi.renameFile(id, payload),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: fileKeys.all }),
  });
};

export const useDeleteFile = () => {
  const queryClient = useQueryClient();
  return useMutation<void, Error, string>({
    mutationFn: (id: string) => filesApi.deleteFile(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: fileKeys.all }),
  });
};

