"""Turn selected Solar icons (Iconify JSON) into a Kotlin file of Compose ImageVectors."""
# Usage: npm pack @iconify-json/solar && tar xzf iconify-json-solar-*.tgz
#        python tools/solar2kt.py package/icons.json app/src/main/kotlin/dev/tsdroid/ui/icon/SolarIcons.kt
import json, sys, re
import xml.etree.ElementTree as ET

src, out = sys.argv[1], sys.argv[2]
icons = json.load(open(src, encoding='utf8'))['icons']
# Solar has no lone check mark (only the double "check-read"), and a single choice in a list needs
# one: this is the first stroke of check-read, re-centred, in Solar's 1.5px round-capped style.
icons['x-check-linear'] = {'body': '<g fill="none" stroke="currentColor" stroke-linecap="round" '
                           'stroke-linejoin="round" stroke-width="1.5"><path d="M5 12.6L9.4 17L19 7"/></g>'}

# Kotlin name -> solar icon name
MAP = [
 # navigation / chrome
 ('Home','home-2-linear'),('HomeBold','home-2-bold'),
 ('Settings','settings-linear'),('SettingsBold','settings-bold'),
 ('Back','alt-arrow-left-linear'),('Forward','alt-arrow-right-linear'),('ChevronDown','alt-arrow-down-linear'),
 ('Close','close-circle-linear'),('CloseBold','close-circle-bold'),('X','close-linear'),
 ('Add','add-linear'),('More','menu-dots-bold'),('MoreVertical','menu-dots-vertical-linear'),
 ('Search','magnifier-linear'),('Check','x-check-linear'),('CheckCircle','check-circle-bold'),
 ('Edit','pen-linear'),('Rename','pen-new-square-linear'),('Trash','trash-bin-trash-linear'),
 ('Refresh','refresh-linear'),('Share','share-linear'),('Copy','copy-linear'),
 ('Download','download-minimalistic-linear'),('Upload','upload-minimalistic-linear'),
 ('Send','plain-linear'),('Star','star-linear'),('StarBold','star-bold'),
 ('Warning','danger-triangle-linear'),('Info','info-circle-linear'),
 # voice
 ('Mic','microphone-3-linear'),('MicBold','microphone-3-bold'),('MicOff','microphone-3-off-linear'),('MicOffBold','microphone-3-off-bold'),
 ('Speaker','volume-loud-linear'),('SpeakerBold','volume-loud-bold'),('SpeakerOff','volume-cross-linear'),('SpeakerOffBold','volume-cross-bold'),
 ('Headphones','headphones-round-sound-linear'),('Soundwave','soundwave-linear'),('Whisper','user-speak-linear'),('WhisperBold','user-speak-bold'),
 # server / people
 ('Server','server-linear'),('ServerBold','server-bold'),('Channel','radio-minimalistic-linear'),
 ('Lock','lock-keyhole-minimalistic-linear'),('User','user-linear'),('UserCircle','user-circle-linear'),
 ('UserRounded','user-rounded-linear'),('UsersGroup','users-group-rounded-linear'),
 ('UserBlock','user-block-linear'),('UserCross','user-cross-linear'),('Forbidden','forbidden-circle-linear'),
 ('Bell','bell-linear'),('HandShake','hand-shake-linear'),
 ('Chat','chat-round-dots-linear'),('ChatBold','chat-round-dots-bold'),('ChatLine','chat-round-line-linear'),
 ('Exit','logout-2-linear'),('Moon','moon-linear'),('MoonBold','moon-bold'),('MinusCircle','minus-circle-linear'),('MinusCircleBold','minus-circle-bold'),
 ('Crown','crown-minimalistic-linear'),('Eye','eye-linear'),('Signal','signal-linear'),
 # files
 ('File','file-text-linear'),('FileBold','file-text-bold'),('FilePlain','file-linear'),('Folder','folder-linear'),('FolderBold','folder-bold'),
 ('FolderAdd','add-folder-linear'),('Gallery','gallery-linear'),('GalleryWide','gallery-wide-linear'),
 # settings rows
 ('Palette','palette-linear'),('Window','widget-4-linear'),('Tuning','tuning-2-linear'),
 ('Key','key-minimalistic-square-linear'),('Export','export-linear'),('Import','import-linear'),
 ('Link','link-round-linear'),('Global','global-linear'),('CloudDownload','cloud-download-linear'),
 ('Battery','battery-charge-linear'),('Shield','shield-check-linear'),('Bug','bug-minimalistic-linear'),
 ('Smartphone','smartphone-linear'),('Layers','layers-minimalistic-linear'),('Bolt','bolt-linear'),
 ('Record','record-circle-linear'),('Sparkles','stars-minimalistic-linear'),('Crop','crop-minimalistic-linear'),
 ('Code','code-linear'),('Heart','heart-linear'),('Database','database-linear'),('Clock','clock-circle-linear'),
]

def num(v, d=0.0):
    try: return float(v)
    except: return d

def fmt(f):
    s = ('%.4f' % f).rstrip('0').rstrip('.')
    return s if s not in ('-0','') else '0'

def shape_to_d(el):
    t = el.tag.split('}')[-1]; a = el.attrib
    if t == 'path': return a['d']
    if t == 'circle':
        cx, cy, r = num(a.get('cx')), num(a.get('cy')), num(a.get('r'))
        return f"M{fmt(cx-r)} {fmt(cy)}a{fmt(r)} {fmt(r)} 0 1 0 {fmt(2*r)} 0a{fmt(r)} {fmt(r)} 0 1 0 {fmt(-2*r)} 0z"
    if t == 'ellipse':
        cx, cy, rx, ry = num(a.get('cx')), num(a.get('cy')), num(a.get('rx')), num(a.get('ry'))
        return f"M{fmt(cx-rx)} {fmt(cy)}a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(2*rx)} 0a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(-2*rx)} 0z"
    if t == 'rect':
        x, y, w, h = num(a.get('x')), num(a.get('y')), num(a.get('width')), num(a.get('height'))
        rx = num(a.get('rx', a.get('ry', 0))); ry = num(a.get('ry', a.get('rx', 0)))
        rx = min(rx, w/2); ry = min(ry, h/2)
        if rx <= 0:
            return f"M{fmt(x)} {fmt(y)}h{fmt(w)}v{fmt(h)}h{fmt(-w)}z"
        return (f"M{fmt(x+rx)} {fmt(y)}h{fmt(w-2*rx)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(ry)}"
                f"v{fmt(h-2*ry)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(ry)}h{fmt(-(w-2*rx))}"
                f"a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(-ry)}v{fmt(-(h-2*ry))}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(-ry)}z")
    if t == 'line':
        return f"M{a.get('x1','0')} {a.get('y1','0')}L{a.get('x2','0')} {a.get('y2','0')}"
    if t in ('polyline','polygon'):
        pts = re.split(r'[\s,]+', a['points'].strip())
        pairs = [f"{pts[i]} {pts[i+1]}" for i in range(0, len(pts)-1, 2)]
        return 'M' + 'L'.join(pairs) + ('z' if t == 'polygon' else '')
    return None

INHERIT = ('fill','stroke','stroke-width','stroke-linecap','stroke-linejoin','fill-rule','clip-rule','opacity','fill-opacity','stroke-opacity')

def walk(el, ctx, outl):
    t = el.tag.split('}')[-1]
    c = dict(ctx)
    op = c.get('opacity', 1.0)
    for k in INHERIT:
        if k in el.attrib:
            if k == 'opacity': op = op * num(el.attrib[k], 1)
            else: c[k] = el.attrib[k]
    c['opacity'] = op
    if t in ('g','svg'):
        for ch in el: walk(ch, c, outl)
        return
    if t in ('defs','mask','clipPath','title'):
        raise ValueError('unsupported element ' + t)
    d = shape_to_d(el)
    if d is None: raise ValueError('unknown element ' + t)
    outl.append((d, c))

def kt_path(d, c):
    fill = c.get('fill', 'currentColor' if 'stroke' not in c else 'none')
    stroke = c.get('stroke', 'none')
    args = [f'"{d}"']
    if fill != 'none': args.append('fill = true')
    if stroke != 'none':
        args.append(f"stroke = {fmt(num(c.get('stroke-width', 1)))}f")
        cap = c.get('stroke-linecap', 'butt'); join = c.get('stroke-linejoin', 'miter')
        if cap != 'butt': args.append(f'cap = StrokeCap.{cap.capitalize()}')
        if join != 'miter': args.append(f'join = StrokeJoin.{join.capitalize()}')
    a = c.get('opacity', 1.0)
    if a != 1.0: args.append(f'alpha = {fmt(a)}f')
    if c.get('fill-rule') == 'evenodd': args.append('evenOdd = true')
    return 'p(' + ', '.join(args) + ')'

lines = []
for kname, sname in MAP:
    if sname not in icons: raise SystemExit('missing icon: ' + sname)
    body = icons[sname]['body']
    root = ET.fromstring('<svg xmlns="http://www.w3.org/2000/svg">' + body + '</svg>')
    paths = []
    walk(root, {'opacity': 1.0}, paths)
    ps = ',\n            '.join(kt_path(d, c) for d, c in paths)
    lines.append(f'    /** solar:{sname} */\n    val {kname}: ImageVector by lazy {{\n        icon(\n            "Solar.{kname}",\n            {ps},\n        )\n    }}\n')

header = '''package dev.tsdroid.ui.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// GENERATED by tools/solar2kt.py from @iconify-json/solar. Do not edit by hand: add the icon to the
// script's MAP and regenerate.
//
// Solar icon set by 480 Design, CC BY 4.0 — https://www.figma.com/community/file/1166831539721848736

/**
 * The app's icon set: Solar, 24x24, 1.5-unit round-cap outlines ("linear") with a solid ("bold")
 * twin for the few places that mark a selected or active state. Every vector is monochrome, so
 * `Icon(tint = ...)` recolours it like any other icon.
 *
 * Sizes are fixed by [IconSize], never per call site, so the set reads as one family.
 */
object Solar {

'''
footer = '''}

/** The only icon sizes the app uses. */
object IconSize {
    /** Inside a dense row: menu items, chips, trailing chevrons. */
    val Small = 18.dp
    /** The default: buttons, list rows, toolbars, tab bars. */
    val Medium = 22.dp
    /** Hero spots: empty states, avatars' fallbacks. */
    val Large = 28.dp
}

private class SolarPath(
    val d: String,
    val fill: Boolean,
    val stroke: Float,
    val cap: StrokeCap,
    val join: StrokeJoin,
    val alpha: Float,
    val evenOdd: Boolean,
)

private fun p(
    d: String,
    fill: Boolean = false,
    stroke: Float = 0f,
    cap: StrokeCap = StrokeCap.Butt,
    join: StrokeJoin = StrokeJoin.Miter,
    alpha: Float = 1f,
    evenOdd: Boolean = false,
) = SolarPath(d, fill, stroke, cap, join, alpha, evenOdd)

private fun icon(name: String, vararg paths: SolarPath): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { path ->
        builder.addPath(
            pathData = PathParser().parsePathString(path.d).toNodes(),
            pathFillType = if (path.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            fill = if (path.fill) SolidColor(Color.Black) else null,
            fillAlpha = path.alpha,
            stroke = if (path.stroke > 0f) SolidColor(Color.Black) else null,
            strokeAlpha = path.alpha,
            strokeLineWidth = path.stroke,
            strokeLineCap = path.cap,
            strokeLineJoin = path.join,
        )
    }
    return builder.build()
}
'''
open(out, 'w', encoding='utf8', newline='\n').write(header + '\n'.join(lines) + footer)
print('wrote', len(MAP), 'icons')
