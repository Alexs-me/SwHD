import 'package:flutter/material.dart';

import '../services/swhite_service.dart';
import '../widgets/thumb.dart';
import 'page.dart';

class VideoToolScreen extends StatefulWidget {
  const VideoToolScreen({super.key, required this.compress});
  final bool compress;

  @override
  State<VideoToolScreen> createState() => _VideoToolScreenState();
}

class _VideoToolScreenState extends State<VideoToolScreen> {
  Map<String, dynamic>? _input;
  Map<String, dynamic>? _result;
  String _format = 'mp4';
  int _crf = 28;
  int _height = 0;
  bool _reencode = false;
  bool _busy = false;
  double _progress = 0;
  int? _session;

  @override
  void initState() {
    super.initState();
    Swhite.channel.setMethodCallHandler((call) async {
      if (!mounted) return;
      if (call.method == 'progress') setState(() => _progress = call.arguments as double);
      if (call.method == 'session') _session = (call.arguments as num).toInt();
    });
  }

  @override
  void dispose() {
    Swhite.channel.setMethodCallHandler(null);
    super.dispose();
  }

  Future<void> _pick() async {
    try {
      final picked = await Swhite.call<Object>('pickVideo');
      if (picked == null || !mounted) return;
      setState(() {
        _input = Swhite.map(picked);
        _result = null;
        final ext = (_input!['name'] as String).split('.').last.toLowerCase();
        _format = !widget.compress && ext == 'mp4' ? 'mkv' : 'mp4';
      });
    } catch (e) {
      if (mounted) toast(context, Swhite.error(e));
    }
  }

  /// Rough guess from typical x264 bitrates; real output depends on content.
  num get _estimate {
    final input = _input!;
    final w = input['width'] as int, h = input['height'] as int;
    var short = w < h ? w : h;
    if (short <= 0) short = 720;
    if (_height > 0 && _height < short) short = _height;
    final base = {23: 4000, 28: 2200, 32: 1300}[_crf]!;
    final kbps = base * (short / 1080) * (short / 1080) + 128;
    final bytes = kbps * (input['durationMs'] as int) / 8;
    return bytes < (input['size'] as int) ? bytes : input['size'] as int;
  }

  Future<void> _run() async {
    setState(() {
      _busy = true;
      _progress = 0;
      _session = null;
    });
    try {
      final input = _input!;
      final saved = Swhite.map(await Swhite.call<Object>('process', {
        'path': input['path'],
        'name': input['name'],
        'durationMs': input['durationMs'],
        'format': _format,
        if (widget.compress) 'crf': _crf,
        if (widget.compress) 'height': _height,
        'reencode': _reencode,
      }));
      await Swhite.addHistory(
        widget.compress ? 'compress' : 'convert',
        saved,
        const {'mp4': 'video/mp4', 'mkv': 'video/x-matroska', 'mov': 'video/quicktime', 'avi': 'video/avi'}[_format]!,
      );
      if (await Swhite.notificationsOn()) {
        await Swhite.call('notify', {'title': 'Swhite selesai', 'text': saved['name']});
      }
      if (!mounted) return;
      setState(() {
        _result = {...saved, 'before': input['size']};
        _input = null;
      });
    } catch (e) {
      // The native side keeps the input after a failure, so it can be retried.
      if (mounted) toast(context, Swhite.error(e));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _choice<T>(String label, Map<T, String> options, T value, ValueChanged<T> onPick) => Padding(
    padding: const EdgeInsets.only(top: 16),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label),
        const SizedBox(height: 8),
        Wrap(
          spacing: 8,
          children: [
            for (final o in options.entries)
              ChoiceChip(
                label: Text(o.value),
                selected: value == o.key,
                onSelected: _busy ? null : (_) => setState(() => onPick(o.key)),
              ),
          ],
        ),
      ],
    ),
  );

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !_busy,
    child: SwhitePage(
      title: widget.compress ? 'Video Compressor' : 'Video Converter',
      children: [
        Hero3d(
          icon: widget.compress ? Icons.movie_creation_outlined : Icons.video_settings,
          text: widget.compress
              ? 'Kompres video agar ukurannya lebih kecil.'
              : 'Ubah format video sesuai kebutuhan.',
        ),
        if (!widget.compress)
          Panel(child: _choice('Format Tujuan', const {'mp4': 'MP4', 'mkv': 'MKV', 'mov': 'MOV', 'avi': 'AVI'}, _format, (v) => _format = v))
        else
          Panel(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                _choice('Kualitas', const {23: 'Tinggi', 28: 'Sedang', 32: 'Rendah'}, _crf, (v) => _crf = v),
                _choice('Resolusi (opsional)', const {0: 'Auto', 1080: '1080p', 720: '720p', 480: '480p'}, _height, (v) => _height = v),
              ],
            ),
          ),
        Panel(
          child: _input == null
              ? OutlinedButton.icon(onPressed: _busy ? null : _pick, icon: const Icon(Icons.video_library_outlined), label: const Text('Pilih Video'))
              : ListTile(
                  contentPadding: EdgeInsets.zero,
                  leading: MediaThumb(uri: Uri.file(_input!['path'] as String).toString(), video: true),
                  title: Text(_input!['name'] as String, maxLines: 1, overflow: TextOverflow.ellipsis),
                  subtitle: Text(Swhite.size(_input!['size'] as int)),
                  trailing: IconButton(tooltip: 'Hapus', icon: const Icon(Icons.close), onPressed: _busy ? null : () => setState(() => _input = null)),
                ),
        ),
        if (!widget.compress)
          Card(
            child: ExpansionTile(
              title: const Text('Pengaturan Lanjutan'),
              children: [
                SwitchListTile(
                  title: const Text('Encode ulang'),
                  subtitle: const Text('Lebih lama, tetapi lebih cocok di banyak pemutar'),
                  value: _reencode,
                  onChanged: _busy ? null : (v) => setState(() => _reencode = v),
                ),
              ],
            ),
          ),
        if (widget.compress && _input != null)
          Panel(child: Text('Perkiraan ukuran hasil: ± ${Swhite.size(_estimate)}')),
        const SizedBox(height: 16),
        if (_busy) ...[
          LinearProgressIndicator(value: _progress),
          TextButton(onPressed: () => Swhite.call('cancel', {'session': _session}), child: const Text('Batalkan')),
        ] else
          BigButton(icon: Icons.play_arrow, label: widget.compress ? 'Mulai Kompresi' : 'Mulai Konversi', onPressed: _input == null ? null : _run),
        if (_result != null) ...[
          const SizedBox(height: 16),
          Panel(
            child: Text(
              'Tersimpan: ${_result!['name']}\n'
              '${widget.compress ? 'Sebelum ${Swhite.size(_result!['before'] as int)} → sesudah ' : 'Ukuran '}'
              '${Swhite.size(_result!['size'] as int)}',
            ),
          ),
        ],
      ],
    ),
  );
}
