import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../services/swhite_service.dart';
import 'page.dart';

class DownloadScreen extends StatefulWidget {
  const DownloadScreen({super.key});

  @override
  State<DownloadScreen> createState() => _DownloadScreenState();
}

class _DownloadScreenState extends State<DownloadScreen> {
  bool _loading = true;
  bool _access = false;
  bool _video = false;
  String? _error;
  List<Map<String, dynamic>> _items = [];
  final _thumbs = <String, Future<Uint8List?>>{};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final access = await Swhite.call<bool>('hasStatusAccess') ?? false;
      final raw = access ? await Swhite.call<List<Object?>>('listStatuses') : null;
      if (!mounted) return;
      setState(() {
        _access = access;
        _items = (raw ?? []).map(Swhite.map).toList();
        _error = null;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = Swhite.error(e);
        _loading = false;
      });
    }
  }

  Future<void> _grant() async {
    try {
      await Swhite.call<bool>('requestStatusAccess');
      await _load();
    } catch (e) {
      if (mounted) toast(context, Swhite.error(e));
    }
  }

  Future<Uint8List?> _thumb(Map<String, dynamic> item, int size) => Swhite.call<Uint8List>('thumbnail', {
    'uri': item['uri'],
    'video': (item['mime'] as String).startsWith('video/'),
    'size': size,
  });

  Future<void> _save(Map<String, dynamic> item) async {
    try {
      final saved = Swhite.map(await Swhite.call<Object>('save', {
        'uri': item['uri'],
        'name': item['name'],
        'mime': item['mime'],
      }));
      final duplicate = saved['duplicate'] == true;
      if (!duplicate) await Swhite.addHistory('status', saved, item['mime'] as String);
      if (mounted) toast(context, duplicate ? 'Sudah ada di galeri.' : 'Tersimpan di galeri (Swhite).');
    } catch (e) {
      if (mounted) toast(context, Swhite.error(e));
    }
  }

  void _preview(Map<String, dynamic> item) {
    final video = (item['mime'] as String).startsWith('video/');
    showDialog<void>(
      context: context,
      builder: (dialog) => AlertDialog(
        contentPadding: const EdgeInsets.all(12),
        content: FutureBuilder<Uint8List?>(
          future: _thumb(item, 1600),
          builder: (_, snap) => SizedBox(
            height: 360,
            width: 320,
            child: snap.data == null
                ? const Center(child: CircularProgressIndicator())
                : Image.memory(snap.data!, fit: BoxFit.contain),
          ),
        ),
        actions: [
          if (video)
            TextButton(
              onPressed: () async {
                try {
                  await Swhite.call('open', {'uri': item['uri'], 'mime': item['mime']});
                } catch (e) {
                  if (mounted) toast(context, Swhite.error(e));
                }
              },
              child: const Text('Putar'),
            ),
          FilledButton(
            onPressed: () {
              Navigator.pop(dialog);
              _save(item);
            },
            child: const Text('Simpan'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final shown = _items.where((i) => (i['mime'] as String).startsWith(_video ? 'video/' : 'image/')).toList();
    return SwhitePage(
      title: 'Download Status',
      actions: [IconButton(tooltip: 'Muat ulang', icon: const Icon(Icons.refresh), onPressed: _load)],
      children: [
        if (_loading)
          const Center(child: CircularProgressIndicator())
        else if (_error != null)
          Text(_error!)
        else if (!_access) ...[
          const Text(
            'Lihat dulu status di WhatsApp, lalu izinkan Swhite membaca folder .Statuses. '
            'Di layar berikutnya, tekan "Gunakan folder ini".',
          ),
          const SizedBox(height: 16),
          FilledButton(onPressed: _grant, child: const Text('Izinkan akses folder status')),
        ] else ...[
          SegmentedButton<bool>(
            segments: const [
              ButtonSegment(value: false, label: Text('Foto')),
              ButtonSegment(value: true, label: Text('Video')),
            ],
            selected: {_video},
            onSelectionChanged: (s) => setState(() => _video = s.first),
          ),
          const SizedBox(height: 16),
          if (shown.isEmpty)
            const Text('Status tidak tersedia. Buka status di WhatsApp dulu, lalu muat ulang.'),
          GridView.count(
            crossAxisCount: 3,
            mainAxisSpacing: 8,
            crossAxisSpacing: 8,
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            children: [
              for (final item in shown)
                ClipRRect(
                  borderRadius: BorderRadius.circular(16),
                  child: InkWell(
                    onTap: () => _preview(item),
                    child: FutureBuilder<Uint8List?>(
                      future: _thumbs.putIfAbsent(item['uri'] as String, () => _thumb(item, 360)),
                      builder: (_, snap) => Stack(
                        fit: StackFit.expand,
                        children: [
                          if (snap.data != null) Image.memory(snap.data!, fit: BoxFit.cover),
                          if (_video) const Icon(Icons.play_circle_outline, size: 36),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ],
      ],
    );
  }
}
