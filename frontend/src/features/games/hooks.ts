import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { Activity, LeaderboardActivity, UpdateSettingsInput } from './types'

export const gameKeys = {
  all: (eventId: string) => ['games', eventId] as const,
  activities: (eventId: string) => ['games', eventId, 'activities'] as const,
  questions: (eventId: string) => ['games', eventId, 'questions'] as const,
  leaderboard: (eventId: string, activity: LeaderboardActivity) => ['games', eventId, 'leaderboard', activity] as const,
  trivia: (eventId: string) => ['games', eventId, 'trivia'] as const,
  emoji: (eventId: string) => ['games', eventId, 'emoji'] as const,
  daily: (eventId: string) => ['games', eventId, 'daily'] as const,
  spin: (eventId: string) => ['games', eventId, 'spin'] as const,
}

export function useActivities(eventId: string, enabled = true) {
  return useQuery({ queryKey: gameKeys.activities(eventId), queryFn: () => api.getActivities(eventId), enabled, retry: false })
}

function useGameMutation<TVars, TData>(eventId: string, fn: (vars: TVars) => Promise<TData>) {
  const client = useQueryClient()
  return useMutation({ mutationFn: fn, onSuccess: () => client.invalidateQueries({ queryKey: gameKeys.all(eventId) }) })
}

export function useUpdateActivity(eventId: string) {
  return useGameMutation(eventId, (v: { activity: Activity; input: UpdateSettingsInput }) => api.updateActivity(eventId, v.activity, v.input))
}

export function useCustomQuestions(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: gameKeys.questions(eventId), queryFn: () => api.getCustomQuestions(eventId), enabled, retry: false })
}

export function useAddCustomQuestion(eventId: string) {
  return useGameMutation(eventId, (input: { question: string; options: string[]; correctIndex: number }) => api.addCustomQuestion(eventId, input))
}

export function useDeleteCustomQuestion(eventId: string) {
  return useGameMutation(eventId, (questionId: string) => api.deleteCustomQuestion(eventId, questionId))
}

export function useLeaderboard(eventId: string, activity: LeaderboardActivity, enabled = true) {
  return useQuery({ queryKey: gameKeys.leaderboard(eventId, activity), queryFn: () => api.getLeaderboard(eventId, activity), enabled, retry: false })
}

export function useTriviaSession(eventId: string) {
  return useQuery({ queryKey: gameKeys.trivia(eventId), queryFn: () => api.getTriviaSession(eventId), retry: false })
}

export function useStartTrivia(eventId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: () => api.startTrivia(eventId),
    onSuccess: (session) => {
      client.setQueryData(gameKeys.trivia(eventId), session)
      void client.invalidateQueries({ queryKey: gameKeys.activities(eventId) })
    },
  })
}

/** Answers keep the session in the cache; the dashboard and leaderboard refresh once an attempt ends. */
export function useAnswerTrivia(eventId: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: (v: { sessionId: string; position: number; choice: number }) => api.answerTrivia(eventId, v.sessionId, { position: v.position, choice: v.choice }),
    onSuccess: (result) => {
      if (result.session.finished) {
        void client.invalidateQueries({ queryKey: gameKeys.activities(eventId) })
        void client.invalidateQueries({ queryKey: gameKeys.leaderboard(eventId, 'TRIVIA') })
      }
    },
  })
}

export function useEmojiBoard(eventId: string) {
  return useQuery({ queryKey: gameKeys.emoji(eventId), queryFn: () => api.getEmojiBoard(eventId), retry: false })
}

export function useGuessEmoji(eventId: string) {
  return useGameMutation(eventId, (v: { key: string; guess: string }) => api.guessEmoji(eventId, v.key, v.guess))
}

export function useGiveUpEmoji(eventId: string) {
  return useGameMutation(eventId, (key: string) => api.giveUpEmoji(eventId, key))
}

export function useDaily(eventId: string) {
  return useQuery({ queryKey: gameKeys.daily(eventId), queryFn: () => api.getDaily(eventId), retry: false })
}

export function useCompleteDaily(eventId: string) {
  return useGameMutation(eventId, (response: string) => api.completeDaily(eventId, response))
}

export function useSpin(eventId: string) {
  return useQuery({ queryKey: gameKeys.spin(eventId), queryFn: () => api.getSpin(eventId), retry: false })
}

/** The result is returned to the wheel first (so it can animate) and the cache refreshes afterwards. */
export function useSpinWheel(eventId: string) {
  return useMutation({ mutationFn: () => api.spin(eventId) })
}

export function useCompleteSpin(eventId: string) {
  return useGameMutation(eventId, () => api.completeSpin(eventId))
}
