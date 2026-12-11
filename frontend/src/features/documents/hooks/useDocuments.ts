import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { documentsApi } from '../../../api/documentsApi';
import type { PageResponse } from '../../../types/common';
import type { CompanyDocument, DocumentDetails, DocumentSearch } from '../../../types/document';

export const documentKeys = {
  all: ['documents'] as const,
  search: (s: DocumentSearch) => ['documents', 'search', s] as const,
  projects: ['documents', 'projects'] as const,
  tags: ['documents', 'tags'] as const,
  storage: ['documents', 'storage'] as const,
};

export const useDocumentSearch = (s: DocumentSearch) =>
  useQuery<PageResponse<CompanyDocument>, Error>({
    queryKey: documentKeys.search(s),
    queryFn: () => documentsApi.search(s),
    placeholderData: keepPreviousData,
    staleTime: 0,
  });

export const useDocumentProjects = () =>
  useQuery<string[], Error>({ queryKey: documentKeys.projects, queryFn: documentsApi.projects, staleTime: 60_000 });

export const useDocumentTags = () =>
  useQuery<string[], Error>({ queryKey: documentKeys.tags, queryFn: documentsApi.tags, staleTime: 60_000 });

export const useDocumentStorage = (enabled: boolean) =>
  useQuery({ queryKey: documentKeys.storage, queryFn: documentsApi.storage, enabled, staleTime: 60_000 });

const useInvalidate = () => {
  const queryClient = useQueryClient();
  return () => queryClient.invalidateQueries({ queryKey: documentKeys.all });
};

export const useUploadDocument = () => {
  const invalidate = useInvalidate();
  return useMutation<CompanyDocument, Error, { file: File; details: DocumentDetails }>({
    mutationFn: ({ file, details }) => documentsApi.upload(file, details),
    onSuccess: invalidate,
  });
};

export const useUpdateDocument = () => {
  const invalidate = useInvalidate();
  return useMutation<CompanyDocument, Error, { id: string; details: DocumentDetails }>({
    mutationFn: ({ id, details }) => documentsApi.updateDetails(id, details),
    onSuccess: invalidate,
  });
};

export const useReplaceDocumentFile = () => {
  const invalidate = useInvalidate();
  return useMutation<CompanyDocument, Error, { id: string; file: File }>({
    mutationFn: ({ id, file }) => documentsApi.replaceFile(id, file),
    onSuccess: invalidate,
  });
};

export const useDeleteDocument = () => {
  const invalidate = useInvalidate();
  return useMutation<void, Error, string>({ mutationFn: documentsApi.remove, onSuccess: invalidate });
};
