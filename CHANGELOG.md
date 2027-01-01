# Changelog

## 0.9.8

- Full screen has the time line strip. The controls fade after 3 seconds while a video plays and stay while it is paused; a tap shows or hides them

## 0.9.7

- Fixed: the preview was squeezed while or after the handle above the controls was dragged

## 0.9.6

- **⋮ → Open in full screen**: only the graded picture, with play for videos
- **Hide** beside the scopes puts all of them away at once; **Show scopes** brings the same set back

## 0.9.5

- **Export for DaVinci Resolve**: one .zip with the original clips, a LUT of each grade, a timeline and a script that builds the project (Export → What → DaVinci Resolve)

## 0.9.4

- Fixed a black band above the controls after they were pushed down: the zoomed picture now reaches their top edge
- With the controls pulled up, pinch to shrink the picture until all of it fits above them

## 0.9.3

- **Zoom fills the black borders**: a magnified picture grows into the space around it instead of staying inside its first frame

## 0.9.2

- **Resize the controls**: drag the handle on their top edge. The scopes move with it, the picture keeps its size behind. Double tap the handle to set it back

## 0.9.1

- **New icon**: a hue ring around joined nodes
- **Warper turned like the vectorscope**: a hue now sits at the same angle on both
- **Warper tools**: Select (tap or drag a box), Move (with a switch to rotate handles around the centre) and Push (a soft brush of any size)

## 0.7

- **Points**: tap the picture to mark up to four spots, hold one to remove it. Each shows with its number on every scope, on the curves and on the warper, live while you grade and while a video plays

## 0.6

- **Easier to hit**: buttons, tabs and choices are 48 dp high for the finger, menus and sliders are taller, too
- **Easier to read**: all texts reach the contrast of WCAG AA in every theme colour; fewer text sizes and greys
- **Clear states**: pictures that are loading pulse, files that can't be read say so; opening a clip shows that it is loading, or why it can't be shown, with a way back; the empty library has a button
- Text boxes say what is wrong instead of ignoring it
- *Export* and *+ Add* stand out as the main actions
- Keyboard, S Pen and screen readers: visible focus on all buttons, choices and sliders, arrow keys change sliders, "selected", "disabled" and "loading" are spoken
- For developers: a design system with tokens and parts, see docs/DESIGN.md

## 0.5

- **The node tree works like the node editor of DaVinci Resolve**: clip and output, small pictures in every node, green points for pictures, blue ones for selections
- **Lines by drag and drop**: connect, lead elsewhere, or drag a line away to disconnect it. A line dropped onto another line makes a mixer there; a node dropped onto a line goes in between
- **Mixers are nodes of their own**: parallel, layer and key mixer. Older grades are converted by themselves
- **Masks into nodes**: the blue input of a node takes the selection of another node, or a black and white picture from a file (*+ Matte*)
- **Connect, Grab, Select**: move nodes freely, or draw a frame around several to move, switch off or delete them together. *Tidy up* arranges the tree again
- What the finger touches lights up at once; places where a line can go get bigger
- **New bar at the bottom** in two halves: tools for the open node (Colour, Select, Effects) and for the whole clip (Nodes, Looks, Clip). All tools of a group are visible, nothing has to be swiped
- **New time line**: the white line stays in the middle and the film moves under it, with small pictures. Throw it, tap a place, pinch from the whole clip down to single frames, double tap for near and far
- **Clipping buttons in the histogram**: the left triangle shows lost shadows in the picture, the right one lost highlights. They fill with colour when something is clipped
- Parallel nodes and layers are one stack in the row of nodes; a tap spreads it out, **›‹** stacks it again
- Fixed: a new app style or theme colour showed only after opening the app again. Nodes, wheels and sliders keep their shape in every style
- Samsung Log: a button opens Samsung's page with the free LUT, and LUTs can be added straight from a .zip
- Up to 32 nodes, mixers included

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
