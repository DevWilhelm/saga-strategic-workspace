import { useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { usersApi } from '../../../api/usersApi';
import { useAuth } from '../../../context/AuthContext';
import type { CurrentUser } from '../../../types/user';
import { userKeys } from './useUsers';

/**
 * The signed-in Admin's direct reports. Admins act on their own and their team's records,
 * but /users/options and the backend's contact responses carry no managerId, so the team
 * comes from /users?managerId=, which does. Other roles don't need it and skip the request.
 */
export const useMyTeam = () => {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const query = useQuery({
    queryKey: [...userKeys.all, 'team', user?.id],
    queryFn: () => usersApi.getUsers({ managerId: user?.id, size: 100 }),
    enabled: isAdmin && Boolean(user?.id),
    staleTime: 5 * 60 * 1000,
  });

  const teamIds = useMemo(
    () => new Set((query.data?.content ?? []).filter((u) => u.managerId === user?.id).map((u) => u.id)),
    [query.data, user?.id]
  );

  return { teamIds, isLoading: isAdmin && query.isLoading };
};

/**
 * Fills in the owner's manager when the record doesn't say: if the owner is in the
 * signed-in Admin's team, that Admin is the manager. Records that do carry
 * ownerManagerId keep it.
 */
export const withOwnerManager = <T extends { ownerId: string; ownerManagerId?: string | null }>(
  resource: T,
  teamIds: Set<string>,
  user: CurrentUser | null
): T & { ownerManagerId: string | null } => ({
  ...resource,
  ownerManagerId:
    resource.ownerManagerId ?? (user && teamIds.has(resource.ownerId) ? user.id : null),
});
