import {type ThreadViewOption} from '#/state/queries/preferences/useThreadPreferences'
import {type ThreadItem} from '#/state/queries/usePostThread'
import {type OnPostSuccessData} from '#/state/shell/composer'
import {type FeedItem} from '#/features/feedFeedback'
import {type app} from '#/lexicons'

export type ThreadPostItem = Extract<ThreadItem, {type: 'threadPost'}>

export type ComposeThreadProps = {
  items: ThreadItem[]
  view: ThreadViewOption
  sort: string
  setView: (view: ThreadViewOption) => void
  setSort: (sort: string) => void
  error?: Error | null
  retry: () => void
  onClassic: () => void
  onReply: () => void
  onReplySuccess: (data: OnPostSuccessData) => void
  onPostVisible: (post: app.bsky.feed.defs.PostView) => void
  threadgateRecord?: app.bsky.feed.threadgate.Main
  anchorFeedItem?: FeedItem
  showReplyPrompt: boolean
  showOtherReplies: boolean
}
