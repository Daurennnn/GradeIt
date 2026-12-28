# Changelog

## 0.4

- **Node tree**: see all nodes and their connections, draw new ones with a finger, cut them, put a node into a line, mix any number of branches as parallel or layers, take over the selection of another node. Older grades are converted by themselves
- **Masks and tracking are easy to find**: *Windows* is now called *Masks*, *Tracking* has its own tool, and ☰ shows all tools in groups
- Fixed: a removed scope couldn't be brought back. Now there is a **+** beside the scopes, and a line to show them again when they are hidden
- Fixed: after changing a curve or the warper, and in the first strip of an exported photo, the picture could be drawn with the wrong table
- A sign in the picture says when a special view is on (false colour, selection, comparison); a tap switches it off, and picking a colour can be cancelled
- The question mark for help is in a circle
- Deleting a version or a look asks first; all keyframes of a node can be removed at once
- Up to 24 nodes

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
