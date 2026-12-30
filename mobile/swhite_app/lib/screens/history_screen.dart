import 'package:flutter/material.dart';

import '../services/swhite_service.dart';
import '../widgets/thumb.dart';
import 'page.dart';

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({super.key});

  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  static const _kinds = {'status': 'Status disimpan', 'convert': 'Dikonversi', 'compress': 'Dikompres', 'swhd': 'SwHD'};
  static const _filters = {
    'Semua': ['status', 'convert', 'compress', 'swhd'],
    'Download': ['status'],
    'Studio': ['convert', 'compress'],
    'SwHD': ['swhd'],
  };
  String _filter = 'Semua';
  String _query = '';
  List<Map<String, dynamic>> _items = [];

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final items = await Swhite.history();
      if (mounted) setState(() => _items = items);
    } catch (e) {
      if (mounted) toast(context, Swhite.error(e));
    }
  }

  Future<void> _act(String action, Map<String, dynamic> item) async {
    try {
      final args = {'uri': item['uri'], 'name': item['name'], 'mime': item['mime'], 'copy': true};
      await Swhite.call<Object>(action, args);
      if (mounted && action == 'save') toast(context, 'Salinan disimpan ke galeri.');
    } catch (e) {
      if (mounted) toast(context, 'File sudah tidak tersedia.');
    }
  }

  Future<void> _clear() async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (dialog) => AlertDialog(
        title: const Text('Bersihkan riwayat?'),
        content: const Text('File di galeri tidak ikut terhapus.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(dialog, false), child: const Text('Batal')),
          TextButton(onPressed: () => Navigator.pop(dialog, true), child: const Text('Bersihkan')),
        ],
      ),
    );
    if (yes != true) return;
    await Swhite.clearHistory();
    await _load();
  }

  String _when(int ms) {
    final t = DateTime.fromMillisecondsSinceEpoch(ms);
    String two(int n) => n.toString().padLeft(2, '0');
    return '${two(t.day)}/${two(t.month)}/${t.year} ${two(t.hour)}.${two(t.minute)}';
  }

  @override
  Widget build(BuildContext context) => SwhitePage(
    title: 'Riwayat',
    actions: [
      if (_items.isNotEmpty)
        IconButton(tooltip: 'Bersihkan riwayat', icon: const Icon(Icons.delete_sweep_outlined), onPressed: _clear),
    ],
    children: [
      TextField(
        decoration: const InputDecoration(hintText: 'Cari nama file', prefixIcon: Icon(Icons.search)),
        onChanged: (v) => setState(() => _query = v.toLowerCase()),
      ),
      const SizedBox(height: 10),
      Wrap(
        spacing: 8,
        children: [
          for (final name in _filters.keys)
            ChoiceChip(label: Text(name), selected: _filter == name, onSelected: (_) => setState(() => _filter = name)),
        ],
      ),
      const SizedBox(height: 10),
      if (_items.isEmpty) const Text('Belum ada riwayat.'),
      for (final item in _items.where((i) =>
          _filters[_filter]!.contains(i['kind']) && (i['name'] as String).toLowerCase().contains(_query)))
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: Card(
            child: ListTile(
              key: ValueKey(item['uri']),
              leading: MediaThumb(uri: item['uri'] as String, video: (item['mime'] as String).startsWith('video/')),
              title: Text(item['name'] as String, maxLines: 1, overflow: TextOverflow.ellipsis),
              subtitle: Text('${_kinds[item['kind']]} • ${Swhite.size(item['size'] as int)}\n${_when(item['time'] as int)}'),
              isThreeLine: true,
              onTap: () => _act('open', item),
              trailing: PopupMenuButton<String>(
                onSelected: (action) => _act(action, item),
                itemBuilder: (_) => const [
                  PopupMenuItem(value: 'open', child: Text('Buka')),
                  PopupMenuItem(value: 'share', child: Text('Bagikan')),
                  PopupMenuItem(value: 'save', child: Text('Simpan lagi')),
                ],
              ),
            ),
          ),
        ),
    ],
  );
}
