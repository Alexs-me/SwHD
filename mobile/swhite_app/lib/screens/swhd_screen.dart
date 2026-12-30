import 'dart:async';

import 'package:flutter/material.dart';

import '../models/native_video_event.dart';
import '../models/processed_clip.dart';
import '../models/quality_profile.dart';
import '../models/self_host.dart';
import '../models/video_source.dart';
import '../services/native_video_service.dart';
import '../services/self_host_bridge.dart';
import '../services/swhite_service.dart';
import '../theme/glass_theme.dart';
import '../widgets/thumb.dart';
import 'page.dart';
import 'self_host_screen.dart';

class SwhdScreen extends StatefulWidget {
  const SwhdScreen({super.key});

  @override
  State<SwhdScreen> createState() => _SwhdScreenState();
}

class _SwhdScreenState extends State<SwhdScreen> {
  final _video = NativeVideoService();
  final _host = SelfHostBridge();
  StreamSubscription<NativeVideoEvent>? _nativeSub;
  StreamSubscription<SelfHostEvent>? _hostSub;

  List<VideoSource> _sources = [];
  List<ProcessedClip> _clips = [];
  QualityProfile _profile = QualityProfile.hd29;
  SelfHostSettings _settings = const SelfHostSettings();
  bool _processing = false;
  bool _sending = false;
  double _progress = 0;
  String _message = '';
  String? _code;
  String? _botNumber;

  bool get _busy => _processing || _sending;

  @override
  void initState() {
    super.initState();
    _nativeSub = _video.events.listen(_onNative, onError: (Object e) => _fail(e));
    _hostSub = _host.events.listen(_onHost);
    _restore();
    
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _showLicenseInfo();
    });
  }

  @override
  void dispose() {
    _nativeSub?.cancel();
    _hostSub?.cancel();
    _host.dispose();
    super.dispose();
  }

  /// Muat pengaturan, dan kode bot yang masih menunggu.
  Future<void> _restore() async {
    try {
      final settings = await _host.loadSettings();
      if (!mounted) return;
      setState(() => _settings = settings);
      if (settings.mode == DeliveryMode.secondNumber && await _host.isRunning()) {
        final status = await _host.status();
        final clips = await _video.getProcessedClips();
        if (!mounted || status.armedCode == null) return;
        setState(() {
          _code = status.armedCode;
          _botNumber = status.me;
          _clips = clips;
          _message = 'Bot masih menunggu kode kamu.';
        });
      }
    } catch (_) {
      // Bot belum berjalan: pakai nilai bawaan.
    }
  }

  void _fail(Object error) {
    if (!mounted) return;
    setState(() {
      _processing = false;
      _sending = false;
    });
    toast(context, error is SelfHostException ? error.message : Swhite.error(error));
  }

  Future<void> _pick({required bool photos}) async {
    try {
      final picked = photos ? await _video.pickPhotos() : await _video.pickVideos();
      if (!mounted || picked.isEmpty) return;
      setState(() {
        _sources = picked;
        _clips = [];
        _code = null;
        _message = '';
        _profile = photos ? QualityProfile.photo5 : QualityProfile.hd29;
      });
    } catch (e) {
      _fail(e);
    }
  }

  Future<void> _process() async {
    setState(() {
      _processing = true;
      _clips = [];
      _progress = 0;
      _message = 'Menyiapkan video...';
    });
    try {
      await _video.startProcessing(videos: _sources, profile: _profile);
    } catch (e) {
      _fail(e);
    }
  }

  Future<void> _onNative(NativeVideoEvent event) async {
    if (!mounted) return;
    setState(() {
      _message = event.message;
      _progress = event.progress.clamp(0, 1).toDouble();
      if (event.type == NativeVideoEventType.cancelled || event.type == NativeVideoEventType.error) {
        _processing = false;
      }
    });
    if (event.type != NativeVideoEventType.completed) return;
    try {
      final clips = await _video.getProcessedClips();
      if (!mounted) return;
      setState(() {
        _clips = clips;
        _processing = false;
      });
      if (await Swhite.notificationsOn()) {
        await Swhite.call('notify', {'title': 'SwHD selesai', 'text': '${clips.length} klip siap.'});
      }
    } catch (e) {
      _fail(e);
    }
  }

  void _onHost(SelfHostEvent event) {
    if (!mounted) return;
    switch (event.name) {
      case 'sendProgress':
        final total = event.integer('total') ?? 1;
        final sent = event.integer('sent') ?? 0;
        setState(() {
          _progress = total == 0 ? 0 : sent / total;
          _message = 'Klip $sent dari $total terkirim.';
        });
      case 'delivered':
        if (event.string('code') != _code) return;
        setState(() {
          _code = null;
          _message = 'Bot sudah mengirim klip ke WhatsApp kamu.';
        });
      case 'deliveryFailed':
        setState(() => _message = 'Pengiriman berhenti. Kirim ulang kodenya untuk mencoba lagi.');
    }
  }

  Future<void> _openSettings() async {
    await Navigator.push(
      context,
      MaterialPageRoute<void>(builder: (_) => SelfHostScreen(bridge: _host, initialSettings: _settings)),
    );
    try {
      final settings = await _host.loadSettings();
      if (mounted) setState(() => _settings = settings);
    } catch (e) {
      _fail(e);
    }
  }

  Future<void> _send() async {
    if (_settings.linkedNumber == null) {
      toast(context, 'Tautkan nomor WhatsApp dulu.');
      return _openSettings();
    }
    setState(() {
      _sending = true;
      _progress = 0;
      _message = 'Menghubungkan ke WhatsApp...';
    });
    try {
      final clips = <SelfHostClip>[
        for (final clip in _clips)
          SelfHostClip(
            path: clip.path,
            width: _profile.width,
            height: _profile.height,
            seconds: clip.durationSeconds.round(),
            thumbnail: await _host.clipThumbnail(clip.path),
          ),
      ];
      if (_settings.mode == DeliveryMode.ownNumber) {
        await _host.sendToSelf(clips);
        if (!mounted) return;
        setState(() => _message = 'Terkirim ke chat "Pesan ke diri sendiri".');
        await _host.disconnect();
      } else {
        final code = SelfHostBridge.newActivationCode();
        final bot = await _host.armDelivery(
          code: code,
          clips: clips,
          expiresAt: DateTime.now().add(const Duration(minutes: 30)),
        );
        if (!mounted) return;
        setState(() {
          _code = code;
          _botNumber = bot;
          _message = 'Kirim kode ini ke bot dari WhatsApp utama (berlaku 30 menit).';
        });
      }
      if (mounted) setState(() => _sending = false);
    } catch (e) {
      _fail(e);
    }
  }

  Future<void> _openBot() async {
    try {
      await _video.openExternalUrl(Uri.https('wa.me', '/$_botNumber', {'text': 'Kode Swhite saya: $_code'}));
    } catch (e) {
      _fail(e);
    }
  }

  Future<void> _cancelCode() async {
    try {
      await _host.cancelDelivery();
      if (mounted) setState(() => _code = null);
    } catch (e) {
      _fail(e);
    }
  }

  Future<void> _saveAll() async {
    try {
      var added = 0;
      for (final clip in _clips) {
        final saved = Swhite.map(await Swhite.call<Object>('save', {
          'uri': Uri.file(clip.path).toString(),
          'name': 'swhd_${clip.sha256.substring(0, 8)}.mp4',
          'mime': 'video/mp4',
        }));
        if (saved['duplicate'] != true) {
          await Swhite.addHistory('swhd', saved, 'video/mp4');
          added++;
        }
      }
      if (mounted) toast(context, added == 0 ? 'Sudah ada di galeri.' : '$added klip tersimpan di galeri.');
    } catch (e) {
      _fail(e);
    }
  }
  
    void _showLicenseInfo() {
    showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Sumber & Lisensi Open-Source'),
        content: const Text(
          'Sistem pemrosesan media di fitur SwHD mengadaptasi proyek open-source WAstatus milik Shamanthnp1 di GitHub.\n\n'
          'Dirilis di bawah lisensi GPL-3.0.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Mengerti Pak!'),
          ),
        ],
      ),
    );
  }

  Widget _check(String text) => Padding(
    padding: const EdgeInsets.only(bottom: 6),
    child: Row(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        const Icon(Icons.check_circle, color: SwhiteTheme.emerald, size: 20),
        const SizedBox(width: 8),
        Flexible(child: Text(text)),
      ],
    ),
  );

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: !_busy,
    child: SwhitePage(
      title: 'SwHD',
      actions: [
        IconButton(tooltip: 'Metode pengiriman', icon: const Icon(Icons.info_outline), onPressed: _busy ? null : _openSettings),
      ],
      children: [
        const Hero3d(icon: Icons.diamond_outlined, text: 'Siapkan video HD untuk status WhatsApp dengan SwHD.'),
        _check('Output sampai 1080p'),
        _check('Dipotong otomatis sesuai batas status'),
        _check('Diproses langsung di ponsel'),
        const SizedBox(height: 10),
        Panel(
          child: Column(
            children: [
              OutlinedButton.icon(onPressed: _busy ? null : () => _pick(photos: false), icon: const Icon(Icons.cloud_upload_outlined), label: const Text('Pilih Video')),
              TextButton(onPressed: _busy ? null : () => _pick(photos: true), child: const Text('atau pilih foto')),
              for (final source in _sources)
                ListTile(
                  contentPadding: EdgeInsets.zero,
                  leading: MediaThumb(uri: Uri.file(source.path).toString(), video: !source.isPhoto),
                  title: Text(source.name, maxLines: 1, overflow: TextOverflow.ellipsis),
                  subtitle: Text(Swhite.size(source.sizeBytes)),
                ),
            ],
          ),
        ),
        if (_sources.isNotEmpty && !_profile.isPhoto)
          Wrap(
            spacing: 8,
            children: [
              for (final profile in QualityProfile.videoProfiles)
                ChoiceChip(
                  label: Text(profile.label),
                  selected: _profile == profile,
                  onSelected: _busy ? null : (_) => setState(() => _profile = profile),
                ),
            ],
          ),
        if (_sources.isNotEmpty && _profile.note != null) Text(_profile.note!),
        const SizedBox(height: 14),
        if (_message.isNotEmpty) Panel(child: Text(_message)),
        if (_busy) ...[
          LinearProgressIndicator(value: _progress),
          if (_processing) TextButton(onPressed: _video.cancelProcessing, child: const Text('Batalkan')),
        ] else ...[
          BigButton(icon: Icons.auto_awesome, label: 'Proses dengan SwHD', onPressed: _sources.isEmpty || _code != null ? null : _process),
          if (_code != null) ...[
            const SizedBox(height: 14),
            Panel(child: SelectableText(_code!, textAlign: TextAlign.center, style: Theme.of(context).textTheme.headlineMedium)),
            BigButton(icon: Icons.chat, label: 'Buka WhatsApp', onPressed: _botNumber == null ? null : _openBot),
            TextButton(onPressed: _cancelCode, child: const Text('Batalkan kode')),
          ] else if (_clips.isNotEmpty) ...[
            const SizedBox(height: 10),
            BigButton(icon: Icons.send, label: 'Kirim HD ke WhatsApp', onPressed: _send),
            const SizedBox(height: 10),
            BigButton(icon: Icons.download, label: 'Simpan ke Galeri', onPressed: _saveAll),
          ],
        ],
      ],
    ),
  );
}
