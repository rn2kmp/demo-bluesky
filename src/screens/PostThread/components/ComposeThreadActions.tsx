import {Children, isValidElement, useEffect, useRef} from 'react'
import {type GestureResponderEvent} from 'react-native'
import {type ThreadAction} from 'react-native-bluesky-kmp'
import * as Clipboard from 'expo-clipboard'
import {AtUri} from '@atproto/syntax'
import {RichText as RichTextAPI} from '@bsky/sdk/richtext'
import {useLingui} from '@lingui/react/macro'
import {useNavigation} from '@react-navigation/native'
import {useQueryClient} from '@tanstack/react-query'

import {useNonReactiveCallback} from '#/lib/hooks/useNonReactiveCallback'
import {useOpenComposer} from '#/lib/hooks/useOpenComposer'
import {makeProfileLink} from '#/lib/routes/links'
import {type NavigationProp} from '#/lib/routes/types'
import {shareUrl} from '#/lib/sharing'
import {toShareUrl} from '#/lib/strings/url-helpers'
import {POST_TOMBSTONE, usePostShadow} from '#/state/cache/post-shadow'
import {useProfileShadow} from '#/state/cache/profile-shadow'
import {
  precachePost,
  usePostLikeMutationQueue,
  usePostRepostMutationQueue,
} from '#/state/queries/post'
import {useProfileFollowMutationQueue} from '#/state/queries/profile'
import {useRequireAuth, useSession} from '#/state/session'
import {useDialogControl} from '#/components/Dialog'
import {PostInteractionSettingsDialog} from '#/components/dialogs/PostInteractionSettingsDialog'
import {SendViaChatDialog} from '#/components/dms/dialogs/ShareViaChatDialog'
import * as Menu from '#/components/Menu'
import {type ItemProps} from '#/components/Menu/types'
import * as ReportDialogMetadataContext from '#/components/moderation/ReportDialog/ReportDialogMetadataContext'
import {usePostBookmark} from '#/components/PostControls/BookmarkButton'
import {
  type PostMenuConfirmation,
  PostMenuItems,
} from '#/components/PostControls/PostMenu/PostMenuItems'
import * as Toast from '#/components/Toast'
import {useAnalytics} from '#/analytics'
import {useFeedItemFeedback} from '#/features/feedFeedback'
import {
  type ComposeThreadProps,
  type ThreadPostItem,
} from './ComposeThread.types'
import {threadAction} from './composeThreadModel'

type MenuEntry = {item: ThreadAction; run: () => void}

export type ThreadActionRequest = {id: string; key: string; serial: number}
export type ThreadMenu = {mode: string; key: string}

export function ComposeThreadActions({
  item,
  menu,
  request,
  onMenu,
  onConfirmation,
  onCompleted,
  onReplySuccess,
  threadgateRecord,
}: {
  item: ThreadPostItem
  menu: ThreadMenu | null
  request: ThreadActionRequest | null
  onMenu: (items: ThreadAction[]) => void
  onConfirmation: (confirmation: PostMenuConfirmation) => void
  onCompleted: (serial: number) => void
  onReplySuccess: ComposeThreadProps['onReplySuccess']
  threadgateRecord: ComposeThreadProps['threadgateRecord']
}) {
  const post = usePostShadow(item.value.post)
  useEffect(() => {
    if (post === POST_TOMBSTONE && request) {
      onCompleted(request.serial)
    }
  }, [onCompleted, post, request])
  if (post === POST_TOMBSTONE) return null

  return (
    <ReportDialogMetadataContext.Provider key={post.uri}>
      <PostActions
        item={item}
        post={post}
        menu={menu}
        request={request}
        onMenu={onMenu}
        onConfirmation={onConfirmation}
        onCompleted={onCompleted}
        onReplySuccess={onReplySuccess}
        threadgateRecord={threadgateRecord}
      />
    </ReportDialogMetadataContext.Provider>
  )
}

function PostActions({
  item,
  post,
  menu,
  request,
  onMenu,
  onConfirmation,
  onCompleted,
  onReplySuccess,
  threadgateRecord,
}: Parameters<typeof ComposeThreadActions>[0] & {
  post: Exclude<ReturnType<typeof usePostShadow>, typeof POST_TOMBSTONE>
}) {
  const {t: l} = useLingui()
  const ax = useAnalytics()
  const navigation = useNavigation<NavigationProp>()
  const queryClient = useQueryClient()
  const {hasSession} = useSession()
  const requireAuth = useRequireAuth()
  const {openComposer} = useOpenComposer()
  const feed = useFeedItemFeedback()
  const logContext = 'PostThreadItem'
  const [like, unlike] = usePostLikeMutationQueue(
    post,
    feed.item?.via,
    feed.feedDescriptor,
    logContext,
  )
  const [repost, unrepost] = usePostRepostMutationQueue(
    post,
    feed.item?.via,
    feed.feedDescriptor,
    logContext,
  )
  const {toggleBookmark} = usePostBookmark({
    post,
    logContext,
    entryPoint: 'BookmarkButton',
  })
  const author = useProfileShadow(post.author)
  const [follow, unfollow] = useProfileFollowMutationQueue(author, logContext)
  const sendViaChat = useDialogControl()
  const interactionSettings = useDialogControl()
  const menuActions = useRef<Map<string, () => void>>(new Map())
  const record = item.value.post.record
  const postUrl = toShareUrl(
    makeProfileLink(post.author, 'post', new AtUri(post.uri).rkey),
  )

  const dispatch = useNonReactiveCallback((id: string) => {
    const blocked =
      post.author.viewer?.blocking ||
      post.author.viewer?.blockedBy ||
      post.author.viewer?.blockingByList
    const authorized = (action: () => unknown) =>
      requireAuth(async () => {
        if (blocked) {
          Toast.show(l`Cannot interact with a blocked user`, {type: 'warning'})
          return
        }
        try {
          await action()
        } catch (error) {
          if (!(error instanceof Error && error.name === 'AbortError')) {
            Toast.show(l`Something went wrong. Please try again.`, {
              type: 'error',
            })
          }
        }
      })

    switch (id) {
      case 'reply':
        authorized(() => {
          ax.metric('post:clickReply', {
            uri: post.uri,
            authorDid: post.author.did,
            logContext,
            feedDescriptor: feed.feedDescriptor,
          })
          openComposer({
            replyTo: {
              uri: post.uri,
              cid: post.cid,
              text: record.text,
              author: post.author,
              embed: post.embed,
              moderation: item.moderation,
              langs: record.langs,
            },
            onPostSuccess: onReplySuccess,
            logContext: 'PostReply',
          })
          feed.send('app.bsky.feed.defs#interactionReply')
        })
        break
      case 'like':
        authorized(() => {
          if (post.viewer?.like) return unlike()
          feed.send('app.bsky.feed.defs#interactionLike')
          return like()
        })
        break
      case 'toggleRepost':
        authorized(() => {
          if (post.viewer?.repost) return unrepost()
          feed.send('app.bsky.feed.defs#interactionRepost')
          return repost()
        })
        break
      case 'quote':
        authorized(() => {
          feed.send('app.bsky.feed.defs#interactionQuote')
          openComposer({quote: post, logContext: 'QuotePost'})
        })
        break
      case 'save':
        requireAuth(toggleBookmark)
        break
      case 'follow':
        authorized(() => (author.viewer?.following ? unfollow() : follow()))
        break
      case 'copyLink':
        void Clipboard.setStringAsync(postUrl).then(() => {
          Toast.show(l`Copied to clipboard`, {type: 'success'})
          feed.send('app.bsky.feed.defs#interactionShare')
        })
        break
      case 'shareLink':
        void shareUrl(postUrl)
        feed.send('app.bsky.feed.defs#interactionShare')
        break
      case 'chat':
        sendViaChat.open()
        break
      case 'editInteractions':
        interactionSettings.open()
        break
      default:
        menuActions.current.get(id)?.()
    }
  })

  const consumed = useRef<number | null>(null)
  useEffect(() => {
    if (request && consumed.current !== request.serial) {
      consumed.current = request.serial
      dispatch(request.id)
      onCompleted(request.serial)
    }
  }, [dispatch, onCompleted, request])

  const capture = useNonReactiveCallback((entries: MenuEntry[]) => {
    menuActions.current = new Map(
      entries.map(({item: action, run}) => [action.id, run]),
    )
    onMenu(entries.map(entry => entry.item))
  })
  const quickMenu =
    menu?.mode === 'reposts'
      ? [
          threadAction(
            'toggleRepost',
            post.viewer?.repost ? l`Remove repost` : l`Repost`,
            {icon: 'repost'},
          ),
          threadAction('quote', l`Quote`, {
            icon: 'quote',
            disabled: !!post.viewer?.embeddingDisabled,
          }),
        ]
      : [
          ...(hasSession ? [threadAction('chat', l`Send via chat`)] : []),
          threadAction('copyLink', l`Copy link`),
          threadAction('shareLink', l`Share via…`, {icon: 'share'}),
          threadAction(
            'save',
            post.viewer?.bookmarked
              ? l`Remove from saved posts`
              : l`Add to saved posts`,
            {icon: 'save'},
          ),
        ]

  return (
    <>
      {menu?.mode === 'menu' || request?.id.startsWith('postMenu/') ? (
        <PostMenuItems
          testID="postDropdownBtn"
          post={post}
          record={record}
          richText={new RichTextAPI({text: record.text, facets: record.facets})}
          timestamp={post.indexedAt}
          threadgateRecord={threadgateRecord}
          logContext={logContext}
          forceGoogleTranslate={false}
          onShowConfirmation={onConfirmation}
          renderMenu={children => (
            <MenuBridge entries={readMenu(children)} onMenu={capture} />
          )}
        />
      ) : menu?.mode === 'reposts' || menu?.mode === 'share' ? (
        <MenuBridge
          entries={quickMenu.map(action => ({item: action, run: () => {}}))}
          onMenu={capture}
        />
      ) : null}
      <SendViaChatDialog
        control={sendViaChat}
        onSelectChat={conversation => {
          precachePost(queryClient, post.uri, post)
          navigation.navigate('MessagesConversation', {
            conversation,
            embed: post.uri,
            embedSource: 'chatSearch',
          })
        }}
      />
      <PostInteractionSettingsDialog
        control={interactionSettings}
        postUri={post.uri}
        rootPostUri={record.reply?.root?.uri ?? post.uri}
        initialThreadgateView={post.threadgate}
      />
    </>
  )
}

function MenuBridge({
  entries,
  onMenu,
}: {
  entries: MenuEntry[]
  onMenu: (entries: MenuEntry[]) => void
}) {
  useEffect(() => onMenu(entries), [entries, onMenu])
  return null
}

function readMenu(children: React.ReactNode, parentKey = ''): MenuEntry[] {
  return Children.toArray(children).flatMap((node, index) => {
    if (!isValidElement<{children?: React.ReactNode}>(node)) return []
    const key = `${parentKey}/${index}`
    if (node.type !== Menu.Item) return readMenu(node.props.children, key)

    const {label, disabled, destructive, onPress, testID} =
      node.props as ItemProps
    return [
      {
        item: threadAction(`postMenu/${key}/${testID ?? ''}`, label, {
          disabled: !!disabled,
          destructive: !!destructive,
        }),
        // Post menu actions take no input from the touch event.
        run: () => onPress(undefined as unknown as GestureResponderEvent),
      },
    ]
  })
}
