# Changelog

## 0.3

- LUTs and saved looks are shown as small pictures of your own clip
- Eight ready-made looks, made of ordinary controls, so you can see and change everything (Looks)
- Compare with another clip side by side: ◧ → Another clip | this one
- The export window hides what a LUT doesn't need, and sizes larger than the clip

## 0.2

- Auto now finds the right black and white for log clips that are transformed last, instead of burning them out
- A hint when a clip looks like log but isn't marked as such
- Single frames of a video come from the video decoder itself, so HDR and log frames have the same colours as in the preview
- Photos with strong colours (Display P3) keep them; photos are shown with up to 4096 pixels
- Playing can repeat between the in and out point
- HDR exports tell the encoder which colours it gets; bit rates stay within what the phone can do; proxies fall back to 8 bits when 10 bits fail
- Clear messages when a phone can't read a video
- Every function is explained in the code reference

## 0.1

First version: library, editor with 15 tools, nodes, seven scopes, tracking, keyframes, proxies, RAW, exports.
