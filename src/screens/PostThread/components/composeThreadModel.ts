import {
  type ThreadAction,
  type ThreadMedia,
  type ThreadRow,
  type ThreadText,
} from 'react-native-bluesky-kmp'
import {AtUri} from '@atproto/syntax'
import {
  moderateFeedGenerator,
  moderatePost,
  moderateUserList,
  type ModerationOpts,
} from '@bsky/sdk/moderation'
import {RichText as RichTextAPI} from '@bsky/sdk/richtext'

import {
  makeCustomFeedLink,
  makeListLink,
  makeProfileLink,
  makeStarterPackLink,
  makeTagLink,
} from '#/lib/routes/links'
import {toShortUrl} from '#/lib/strings/url-helpers'
import {app} from '#/lexicons'
import * as bsky from '#/types/bsky'

export function threadAction(
  id: string,
  label: string,
  options: Partial<Omit<ThreadAction, 'id' | 'label'>> = {},
): ThreadAction {
  return {
    id,
    label,
    icon: '',
    value: '',
    selected: false,
    disabled: false,
    destructive: false,
    ...options,
  }
}

export function threadRow(
  key: string,
  kind: string,
  options: Partial<Omit<ThreadRow, 'key' | 'kind'>> = {},
): ThreadRow {
  return {
    key,
    kind,
    depth: 1,
    author: '',
    handle: '',
    avatar: null,
    verification: '',
    timestamp: '',
    text: [],
    media: [],
    controls: [],
    stats: [],
    knownLikers: null,
    follow: null,
    parentLine: false,
    childLine: false,
    indent: 0,
    notice: '',
    hideContent: false,
    canReveal: false,
    mediaNotice: '',
    canRevealMedia: false,
    postNumber: '',
    translation: '',
    translateAction: null,
    dateActions: [],
    ...options,
  }
}

export function getThreadText(record: app.bsky.feed.post.Main): ThreadText[] {
  return Array.from(
    new RichTextAPI({text: record.text, facets: record.facets}).segments(),
    segment => {
      if (
        segment.mention &&
        bsky.matches(app.bsky.richtext.facet.mention, segment.mention)
      ) {
        return {text: segment.text, target: `/profile/${segment.mention.did}`}
      }
      if (
        segment.link &&
        bsky.matches(app.bsky.richtext.facet.link, segment.link)
      ) {
        const {uri} = segment.link
        return {
          text: toShortUrl(segment.text),
          target: /^https?:\/\//i.test(uri) ? uri : null,
        }
      }
      if (
        segment.tag &&
        bsky.matches(app.bsky.richtext.facet.tag, segment.tag)
      ) {
        return {text: segment.text, target: makeTagLink(segment.tag.tag)}
      }
      return {text: segment.text, target: null}
    },
  )
}

export function getThreadMedia(
  embed: app.bsky.feed.defs.PostView['embed'],
  unavailable: string,
  moderationOpts: ModerationOpts | undefined,
): ThreadMedia[] {
  const shape = (ratio?: {width: number; height: number}) =>
    ratio && ratio.width > 0 && ratio.height > 0
      ? ratio.width / ratio.height
      : 1
  const media = (
    kind: string,
    options: Partial<Omit<ThreadMedia, 'kind'>>,
  ): ThreadMedia => ({
    kind,
    source: '',
    thumbnail: '',
    title: '',
    description: '',
    aspectRatio: 1,
    target: '',
    ...options,
  })

  if (bsky.isType(app.bsky.embed.images.view, embed)) {
    return embed.images.map(image =>
      media('image', {
        source: image.fullsize,
        thumbnail: image.thumb,
        description: image.alt,
        aspectRatio: shape(image.aspectRatio),
      }),
    )
  }
  if (bsky.isType(app.bsky.embed.video.view, embed)) {
    return [
      media('video', {
        source: embed.playlist,
        thumbnail: embed.thumbnail ?? '',
        description: embed.alt ?? '',
        aspectRatio: shape(embed.aspectRatio),
      }),
    ]
  }
  if (bsky.isType(app.bsky.embed.external.view, embed)) {
    const external = embed.external
    if (bsky.isType(app.bsky.embed.external.viewGallery, external)) {
      if (external.labels?.length)
        return [media('external', {title: unavailable})]
      return external.items.flatMap(image =>
        bsky.isType(app.bsky.embed.external.viewGalleryImage, image)
          ? [
              media('image', {
                source: image.fullsize,
                thumbnail: image.thumbnail,
                description: image.alt ?? '',
                aspectRatio: shape(image.aspectRatio),
              }),
            ]
          : [],
      )
    }
    if (bsky.isType(app.bsky.embed.external.viewArticle, external)) {
      return external.labels?.length
        ? [media('external', {title: unavailable})]
        : [
            media('external', {
              source: external.uri,
              target: external.uri,
              title: external.title,
              description: external.description,
              thumbnail: external.image ?? '',
            }),
          ]
    }
    if ('uri' in external) {
      return [
        media('external', {
          source: typeof external.uri === 'string' ? external.uri : '',
          target: typeof external.uri === 'string' ? external.uri : '',
          title: typeof external.title === 'string' ? external.title : '',
          description:
            typeof external.description === 'string'
              ? external.description
              : '',
          thumbnail:
            'thumb' in external && typeof external.thumb === 'string'
              ? external.thumb
              : '',
        }),
      ]
    }
  }
  if (bsky.isType(app.bsky.embed.recordWithMedia.view, embed)) {
    return [
      ...getThreadMedia(embed.media, unavailable, moderationOpts),
      ...getThreadMedia(
        {...embed.record, $type: 'app.bsky.embed.record#view'},
        unavailable,
        moderationOpts,
      ),
    ]
  }
  if (bsky.isType(app.bsky.embed.record.view, embed)) {
    const quote = embed.record
    if (bsky.isType(app.bsky.feed.defs.generatorView, quote)) {
      const restriction = moderationOpts
        ? moderateFeedGenerator(quote, moderationOpts).ui('contentList')
        : undefined
      if (restriction?.filter || restriction?.blur) {
        return [media('quote', {title: unavailable})]
      }
      const {host, rkey} = new AtUri(quote.uri)
      return [
        media('quote', {
          title: quote.displayName,
          description: quote.description ?? '',
          thumbnail: quote.avatar ?? '',
          target: makeCustomFeedLink(host, rkey),
        }),
      ]
    }
    if (bsky.isType(app.bsky.graph.defs.listView, quote)) {
      const restriction = moderationOpts
        ? moderateUserList(quote, moderationOpts).ui('contentList')
        : undefined
      if (restriction?.filter || restriction?.blur) {
        return [media('quote', {title: unavailable})]
      }
      const {host, rkey} = new AtUri(quote.uri)
      return [
        media('quote', {
          title: quote.name,
          description: quote.description ?? '',
          target: makeListLink(host, rkey),
        }),
      ]
    }
    if (bsky.isType(app.bsky.graph.defs.starterPackViewBasic, quote)) {
      const {rkey} = new AtUri(quote.uri)
      return [
        media('quote', {
          title: bsky.isType(app.bsky.graph.starterpack, quote.record)
            ? quote.record.name
            : quote.creator.displayName || quote.creator.handle,
          target: makeStarterPackLink(quote.creator.did, rkey),
        }),
      ]
    }
    if (!bsky.isType(app.bsky.embed.record.viewRecord, quote)) {
      return [media('quote', {title: unavailable})]
    }
    const uri = new AtUri(quote.uri)
    const target = makeProfileLink(
      quote.author,
      uri.collection.split('.').at(-1) ?? 'post',
      uri.rkey,
    )
    const restriction = moderationOpts
      ? moderatePost(
          {
            ...quote,
            $type: 'app.bsky.feed.defs#postView',
            record: quote.value,
            embed: quote.embeds?.[0],
          },
          moderationOpts,
        ).ui('contentList')
      : undefined
    const unsafe =
      restriction?.filter ||
      restriction?.blur ||
      !!(
        quote.labels?.length ||
        quote.author.labels?.length ||
        quote.author.viewer?.muted ||
        quote.author.viewer?.blocking ||
        quote.author.viewer?.blockingByList ||
        quote.author.viewer?.blockedBy
      )
    return [
      media('quote', {
        title: unsafe
          ? unavailable
          : quote.author.displayName || quote.author.handle,
        description:
          !unsafe && bsky.isType(app.bsky.feed.post, quote.value)
            ? quote.value.text
            : '',
        target: unsafe ? '' : target,
      }),
    ]
  }
  return []
}
