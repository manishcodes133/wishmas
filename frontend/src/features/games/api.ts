import { apiClient } from '@/services/apiClient'
import type {
  ActivitiesOverview,
  Activity,
  ActivitySettings,
  AnswerResult,
  CustomQuestion,
  DailyView,
  EmojiBoard,
  Leaderboard,
  LeaderboardActivity,
  Puzzle,
  SpinResult,
  SpinView,
  TriviaSession,
  UpdateSettingsInput,
} from './types'

const base = (eventId: string) => `/api/v1/events/${eventId}`

export async function getActivities(eventId: string): Promise<ActivitiesOverview> {
  const { data } = await apiClient.get<ActivitiesOverview>(`${base(eventId)}/activities`)
  return data
}

export async function updateActivity(eventId: string, activity: Activity, input: UpdateSettingsInput): Promise<ActivitySettings> {
  const { data } = await apiClient.put<ActivitySettings>(`${base(eventId)}/activities/${activity}`, input)
  return data
}

export async function getCustomQuestions(eventId: string): Promise<CustomQuestion[]> {
  const { data } = await apiClient.get<CustomQuestion[]>(`${base(eventId)}/activities/trivia/questions`)
  return data
}

export async function addCustomQuestion(eventId: string, input: { question: string; options: string[]; correctIndex: number }): Promise<CustomQuestion> {
  const { data } = await apiClient.post<CustomQuestion>(`${base(eventId)}/activities/trivia/questions`, input)
  return data
}

export async function deleteCustomQuestion(eventId: string, questionId: string): Promise<void> {
  await apiClient.delete(`${base(eventId)}/activities/trivia/questions/${questionId}`)
}

export async function getLeaderboard(eventId: string, activity: LeaderboardActivity): Promise<Leaderboard> {
  const { data } = await apiClient.get<Leaderboard>(`${base(eventId)}/games/${activity}/leaderboard`)
  return data
}

/** The running attempt, or null (204). */
export async function getTriviaSession(eventId: string): Promise<TriviaSession | null> {
  const response = await apiClient.get<TriviaSession | ''>(`${base(eventId)}/games/trivia/session`)
  return response.status === 204 || !response.data ? null : response.data
}

export async function startTrivia(eventId: string): Promise<TriviaSession> {
  const { data } = await apiClient.post<TriviaSession>(`${base(eventId)}/games/trivia/session`)
  return data
}

export async function answerTrivia(eventId: string, sessionId: string, input: { position: number; choice: number }): Promise<AnswerResult> {
  const { data } = await apiClient.post<AnswerResult>(`${base(eventId)}/games/trivia/session/${sessionId}/answers`, input)
  return data
}

export async function getEmojiBoard(eventId: string): Promise<EmojiBoard> {
  const { data } = await apiClient.get<EmojiBoard>(`${base(eventId)}/games/emoji`)
  return data
}

export async function guessEmoji(eventId: string, key: string, guess: string): Promise<{ correct: boolean; puzzle: Puzzle }> {
  const { data } = await apiClient.post<{ correct: boolean; puzzle: Puzzle }>(`${base(eventId)}/games/emoji/${key}/guesses`, { guess })
  return data
}

export async function giveUpEmoji(eventId: string, key: string): Promise<Puzzle> {
  const { data } = await apiClient.post<Puzzle>(`${base(eventId)}/games/emoji/${key}/give-up`)
  return data
}

export async function getDaily(eventId: string): Promise<DailyView> {
  const { data } = await apiClient.get<DailyView>(`${base(eventId)}/games/daily`)
  return data
}

export async function completeDaily(eventId: string, response: string): Promise<DailyView> {
  const { data } = await apiClient.post<DailyView>(`${base(eventId)}/games/daily`, { response: response.trim() || null })
  return data
}

export async function getSpin(eventId: string): Promise<SpinView> {
  const { data } = await apiClient.get<SpinView>(`${base(eventId)}/games/spin`)
  return data
}

export async function spin(eventId: string): Promise<SpinResult> {
  const { data } = await apiClient.post<SpinResult>(`${base(eventId)}/games/spin`)
  return data
}

export async function completeSpin(eventId: string): Promise<SpinResult> {
  const { data } = await apiClient.post<SpinResult>(`${base(eventId)}/games/spin/complete`)
  return data
}
