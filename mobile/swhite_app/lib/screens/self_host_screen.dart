import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:qr_flutter/qr_flutter.dart';

import '../models/self_host.dart';
import '../services/self_host_bridge.dart';
import '../theme/glass_theme.dart';

/// Chooses how clips reach WhatsApp, and links / unlinks the self-host number.
class SelfHostScreen extends StatefulWidget {
  const SelfHostScreen({
    super.key,
    required this.bridge,
    required this.initialSettings,
  });

  final SelfHostBridge bridge;
  final SelfHostSettings initialSettings;

  @override
  State<SelfHostScreen> createState() => _SelfHostScreenState();
}

class _SelfHostScreenState extends State<SelfHostScreen> {
  final _numberController = TextEditingController();
  late SelfHostSettings _settings;
  StreamSubscription<SelfHostEvent>? _events;
  Timer? _ticker;

  SelfHostStatus? _status;
  bool _starting = false;
  bool _working = false;
  String? _pairingCode;
  DateTime? _pairingExpiresAt;
  String? _qrData;
  String? _notice;
  bool _noticeIsError = false;

  SelfHostBridge get _bridge => widget.bridge;
  bool get _linked => _status?.linked ?? false;
  String? get _linkedNumber => _status?.me ?? _settings.linkedNumber;

  @override
  void initState() {
    super.initState();
    _settings = widget.initialSettings;
    _events = _bridge.events.listen(_onEvent);
    _ticker = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted &&
          (_pairingExpiresAt != null || _status?.pairingRetryAt != null)) {
        setState(() {});
      }
    });
    if (true) unawaited(_refresh());
  }

  @override
  void dispose() {
    _events?.cancel();
    _ticker?.cancel();
    _numberController.dispose();
    // The bot stops by itself once nothing needs it.
    unawaited(_bridge.disconnect());
    super.dispose();
  }

  // ---------------------------------------------------------------------
  // Bot state
  // ---------------------------------------------------------------------
  Future<void> _refresh() async {
    setState(() => _starting = true);
    try {
      await _bridge.requestNotificationPermission();
      final status = await _bridge.status();
      if (!mounted) return;
      _applyStatus(status);
    } catch (error) {
      _showNotice(_text(error), error: true);
    } finally {
      if (mounted) setState(() => _starting = false);
    }
  }

  void _applyStatus(SelfHostStatus status) {
    setState(() {
      _status = status;
      if (status.linkingMethod == 'code' && status.pairingCode != null) {
        _pairingCode = status.pairingCode;
        _pairingExpiresAt = status.pairingExpiresAt;
      }
      if (status.linkingMethod == null) {
        _pairingCode = null;
        _pairingExpiresAt = null;
        _qrData = null;
      }
    });
    final number = status.linked ? status.me : null;
    if (number != _settings.linkedNumber) {
      _saveSettings(
        _settings.copyWith(
          linkedNumber: number,
          clearLinkedNumber: number == null,
        ),
      );
    }
  }

  void _onEvent(SelfHostEvent event) {
    if (!mounted) return;
    switch (event.name) {
      case 'state':
        final status = event.status;
        if (status != null) _applyStatus(status);
      case 'pairingCode':
        setState(() {
          _pairingCode = event.string('code');
          _pairingExpiresAt = event.date('expiresAt');
          _qrData = null;
        });
      case 'qr':
        setState(() => _qrData = event.string('data'));
      case 'linked':
        setState(() {
          _pairingCode = null;
          _pairingExpiresAt = null;
          _qrData = null;
        });
        _showNotice('Tertaut. Ponsel ini sekarang bisa mengirim klip dari nomor itu.');
      case 'linkEnded':
        setState(() {
          _pairingCode = null;
          _pairingExpiresAt = null;
          _qrData = null;
        });
        final message = switch (event.string('reason')) {
          'expired' =>
            'Kode kedaluwarsa. Minta kode baru.',
          'rateLimited' =>
            'WhatsApp membatasi kode baru untuk nomor ini. Coba lagi satu jam lagi, atau pakai QR dari ponsel lain.',
          'refused' =>
            'WhatsApp menolak permintaan kode. Coba lagi nanti, atau pakai QR.',
          'cancelled' || 'restarted' => null,
          _ => 'Penautan berhenti. Coba lagi.',
        };
        if (message != null) _showNotice(message, error: true);
      case 'loggedOut':
        _showNotice(
          event.string('reason') == 'user'
              ? 'Terputus. Swhite tidak lagi punya akses ke nomor itu.'
              : 'WhatsApp mengeluarkan ponsel ini dari nomor itu. Tautkan lagi untuk lanjut mengirim.',
          error: event.string('reason') != 'user',
        );
      case 'disconnected':
        // The bot stops itself when idle. Keep showing the linked number
        // (the next action starts it again); a code or QR it was showing
        // is gone with it.
        setState(() {
          _pairingCode = null;
          _pairingExpiresAt = null;
          _qrData = null;
        });
    }
  }

  // ---------------------------------------------------------------------
  // Actions
  // ---------------------------------------------------------------------
  Future<void> _selectMode(DeliveryMode mode) async {
    if (mode == _settings.mode || _working) return;
    await _saveSettings(_settings.copyWith(mode: mode));
    setState(() => _notice = null);
    if (_status == null) await _refresh();
  }

  Future<void> _saveSettings(SelfHostSettings settings) async {
    setState(() => _settings = settings);
    try {
      await _bridge.saveSettings(settings);
    } catch (_) {
      // Keep the in-memory choice; it is retried on the next change.
    }
  }

  Future<void> _requestCode() async {
    final digits = _numberController.text.replaceAll(RegExp(r'\D'), '');
    if (digits.length < 10 || digits.length > 15) {
      _showNotice(
        'Masukkan nomor lengkap dengan kode negara, contoh +62 812 3456 7890.',
        error: true,
      );
      return;
    }
    await _run(() async {
      await _bridge.linkWithCode(digits);
      _showNotice('Meminta kode ke WhatsApp...');
    });
  }

  Future<void> _linkWithQr() => _run(() async {
    await _bridge.linkWithQr();
    _showNotice('Menunggu kode QR...');
  });

  Future<void> _cancelLink() => _run(_bridge.cancelLink);

  Future<void> _sendTest() => _run(() async {
    await _bridge.sendTest();
    _showNotice(
      'Pesan tes terkirim ke ${_formatNumber(_linkedNumber)} (chat diri sendiri).',
    );
  });

  Future<void> _disconnect() async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Putuskan nomor ini?'),
        content: Text(
          'Swhite akan keluar dari ${_formatNumber(_linkedNumber)} dan terhapus dari Perangkat tertaut.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Batal'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Putuskan'),
          ),
        ],
      ),
    );
    if (confirmed != true) return;
    await _run(() async {
      final removed = await _bridge.logout();
      await _saveSettings(_settings.copyWith(clearLinkedNumber: true));
      _showNotice(
        removed
            ? 'Terputus dan dihapus dari Perangkat tertaut.'
            : 'Terputus di sini. WhatsApp tidak terjangkau, jadi hapus juga "Chrome (Windows)" dari Perangkat tertaut.',
      );
    });
  }

  Future<void> _copyCode() async {
    final code = _pairingCode;
    if (code == null) return;
    await Clipboard.setData(ClipboardData(text: code.replaceAll('-', '')));
    _showNotice('Kode disalin. Tempel di WhatsApp.');
  }

  Future<void> _run(Future<void> Function() action) async {
    if (_working) return;
    setState(() => _working = true);
    try {
      await action();
      final status = await _bridge.status();
      if (mounted) _applyStatus(status);
    } catch (error) {
      _showNotice(_text(error), error: true);
    } finally {
      if (mounted) setState(() => _working = false);
    }
  }

  void _showNotice(String text, {bool error = false}) {
    if (!mounted) return;
    setState(() {
      _notice = text;
      _noticeIsError = error;
    });
  }

  static String _text(Object error) {
    if (error is SelfHostException) {
      if (error.code == 'RATE_LIMITED') {
        return 'Supaya tidak diblokir, maksimal 2 kode tiap 10 menit. Tunggu beberapa menit atau pakai QR.';
      }
      return error.message;
    }
    if (error is PlatformException) return error.message ?? error.code;
    return error.toString();
  }

  static String _formatNumber(String? digits) =>
      digits == null || digits.isEmpty ? 'nomor itu' : '+$digits';

  // ---------------------------------------------------------------------
  // UI
  // ---------------------------------------------------------------------
  @override
  Widget build(BuildContext context) {
    final mode = _settings.mode;
    return GlassBackground(child: Scaffold(
      appBar: AppBar(title: const Text('Metode pengiriman')),
      body: GlassBackground(
        child: SafeArea(
        top: false,
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 720),
            child: ListView(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 40),
              children: [
                Text(
                  'Pilih siapa yang mengirim klip ke WhatsApp.',
                  style: Theme.of(context).textTheme.bodyLarge,
                ),
                const SizedBox(height: 16),
                for (final option in DeliveryMode.values) ...[
                  _ModeCard(
                    mode: option,
                    selected: option == mode,
                    enabled: !_working,
                    onTap: () => _selectMode(option),
                  ),
                  const SizedBox(height: 10),
                ],
                ...[
                  const SizedBox(height: 10),
                  _buildLinkCard(context, mode),
                  if (_notice != null) ...[
                    const SizedBox(height: 12),
                    _Notice(text: _notice!, error: _noticeIsError),
                  ],
                  const SizedBox(height: 16),
                  const _RiskCard(),
                ],
              ],
            ),
          ),
        ),
      ),
      ),
    ));
  }

  Widget _buildLinkCard(BuildContext context, DeliveryMode mode) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final ownNumber = mode == DeliveryMode.ownNumber;
    final title = ownNumber ? 'Nomor WhatsApp kamu' : 'Nomor bot kamu';

    Widget body;
    if (_starting && _status == null) {
      body = const Row(
        children: [
          SizedBox.square(
            dimension: 22,
            child: CircularProgressIndicator(strokeWidth: 2.5),
          ),
          SizedBox(width: 14),
          Expanded(child: Text('Memulai pengiriman di ponsel ini...')),
        ],
      );
    } else if (_linked) {
      body = Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Icon(Icons.check_circle, color: scheme.primary),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  'Linked: ${_formatNumber(_linkedNumber)}',
                  style: theme.textTheme.titleMedium,
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            'Muncul sebagai "Chrome (Windows)" di Perangkat tertaut.',
            style: theme.textTheme.bodySmall?.copyWith(
              color: scheme.onSurfaceVariant,
            ),
          ),
          const SizedBox(height: 16),
          OutlinedButton.icon(
            onPressed: _working ? null : _sendTest,
            icon: const Icon(Icons.chat_outlined),
            label: const Text('Kirim pesan tes'),
          ),
          const SizedBox(height: 8),
          TextButton.icon(
            onPressed: _working ? null : _disconnect,
            icon: const Icon(Icons.link_off),
            label: const Text('Putuskan nomor ini'),
          ),
        ],
      );
    } else if (_pairingCode != null) {
      body = _PairingCodePanel(
        code: _pairingCode!,
        expiresAt: _pairingExpiresAt,
        onCopy: _copyCode,
        onCancel: _working ? null : _cancelLink,
      );
    } else if (_qrData != null) {
      body = Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            'Di WhatsApp tersebut: Setelan > Perangkat tertaut > Tautkan perangkat, lalu pindai kode ini.',
            style: theme.textTheme.bodyMedium,
          ),
          const SizedBox(height: 14),
          Center(
            child: Semantics(
              label: 'Kode QR untuk menautkan WhatsApp, diperbarui tiap 20 detik.',
              child: Container(
                padding: const EdgeInsets.all(12),
                color: Colors.white,
                child: QrImageView(
                  data: _qrData!,
                  size: 250,
                  backgroundColor: Colors.white,
                ),
              ),
            ),
          ),
          const SizedBox(height: 10),
          Text(
            'Kode diperbarui otomatis. Kamera ponsel ini tidak bisa memindainya: pakai ponsel lain atau tautkan dengan kode.',
            style: theme.textTheme.bodySmall?.copyWith(
              color: scheme.onSurfaceVariant,
            ),
          ),
          const SizedBox(height: 10),
          TextButton(
            onPressed: _working ? null : _cancelLink,
            child: const Text('Batal'),
          ),
        ],
      );
    } else {
      final retryAt = _status?.pairingRetryAt;
      final waiting =
          retryAt != null && retryAt.isAfter(DateTime.now().toUtc());
      body = Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          TextField(
            controller: _numberController,
            enabled: !_working,
            keyboardType: TextInputType.phone,
            autofillHints: const [AutofillHints.telephoneNumber],
            decoration: InputDecoration(
              labelText: ownNumber
                  ? 'Nomor telepon dengan kode negara'
                  : 'Nomor bot dengan kode negara',
              hintText: '+91 98765 43210',
              helperText: 'Contoh +62 812 3456 7890.',
              border: const OutlineInputBorder(),
            ),
          ),
          const SizedBox(height: 14),
          FilledButton.icon(
            onPressed: _working || waiting ? null : _requestCode,
            icon: _working
                ? const SizedBox.square(
                    dimension: 20,
                    child: CircularProgressIndicator(strokeWidth: 2.5),
                  )
                : const Icon(Icons.pin_outlined),
            label: const Text('Minta kode tautan'),
          ),
          if (waiting) ...[
            const SizedBox(height: 8),
            Text(
              'Bisa minta kode lagi dalam ${_untilText(retryAt)}.',
              style: theme.textTheme.bodySmall,
            ),
          ],
          const SizedBox(height: 6),
          TextButton(
            onPressed: _working ? null : _linkWithQr,
            child: const Text(
              'Pakai kode QR (WhatsApp di ponsel lain)',
            ),
          ),
        ],
      );
    }

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Semantics(
              header: true,
              child: Text(title, style: theme.textTheme.titleLarge),
            ),
            const SizedBox(height: 14),
            body,
          ],
        ),
      ),
    );
  }

  static String _untilText(DateTime until) {
    final remaining = until.difference(DateTime.now().toUtc());
    if (remaining.inMinutes >= 1) return '${remaining.inMinutes + 1} min';
    return '${remaining.inSeconds.clamp(1, 59)} s';
  }
}

class _ModeCard extends StatelessWidget {
  const _ModeCard({
    required this.mode,
    required this.selected,
    required this.enabled,
    required this.onTap,
  });

  final DeliveryMode mode;
  final bool selected;
  final bool enabled;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final description = switch (mode) {
      DeliveryMode.ownNumber =>
        'Tautkan WhatsApp kamu. Ponsel ini mengirim klip ke chat diri sendiri.',
      DeliveryMode.secondNumber =>
        'Tautkan nomor kedua sebagai bot. Kirim kode dari WhatsApp utama, bot membalas dengan klipmu.',
    };
    final icon = switch (mode) {
      DeliveryMode.ownNumber => Icons.person_outline,
      DeliveryMode.secondNumber => Icons.smart_toy_outlined,
    };
    final active = enabled;
    return Semantics(
      button: true,
      selected: selected,
      enabled: active,
      label: '${mode.label}. $description',
      child: ExcludeSemantics(
        child: Opacity(
          opacity: 1.0,
          child: Material(
            color: selected
                ? scheme.primaryContainer
                : scheme.surfaceContainerLow,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(17),
              side: BorderSide(
                color: selected ? scheme.primary : scheme.outlineVariant,
                width: selected ? 2 : 1,
              ),
            ),
            child: InkWell(
              onTap: active ? onTap : null,
              borderRadius: BorderRadius.circular(17),
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Icon(
                      selected
                          ? Icons.radio_button_checked
                          : Icons.radio_button_off,
                      color: selected
                          ? scheme.primary
                          : scheme.onSurfaceVariant,
                    ),
                    const SizedBox(width: 13),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Icon(icon, size: 20),
                              const SizedBox(width: 8),
                              Expanded(
                                child: Text(
                                  mode.label,
                                  style: theme.textTheme.titleMedium,
                                ),
                              ),
                            ],
                          ),
                          
                          const SizedBox(height: 4),
                          Text(
                            description,
                            style: theme.textTheme.bodySmall?.copyWith(
                              color: selected
                                  ? scheme.onPrimaryContainer
                                  : scheme.onSurfaceVariant,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Play build: says the self-host methods are in Swhite and links to
/// the website page that explains and offers it (never straight to an APK).
class _PairingCodePanel extends StatelessWidget {
  const _PairingCodePanel({
    required this.code,
    required this.expiresAt,
    required this.onCopy,
    required this.onCancel,
  });

  final String code;
  final DateTime? expiresAt;
  final VoidCallback onCopy;
  final VoidCallback? onCancel;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final remaining = expiresAt?.difference(DateTime.now().toUtc());
    final seconds = remaining == null || remaining.isNegative
        ? 0
        : remaining.inSeconds;
    final timeText =
        '${seconds ~/ 60}:${(seconds % 60).toString().padLeft(2, '0')}';
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Container(
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            color: scheme.primaryContainer,
            borderRadius: BorderRadius.circular(18),
          ),
          child: Column(
            children: [
              Text('Kode tautan', style: theme.textTheme.labelMedium),
              const SizedBox(height: 6),
              Semantics(
                liveRegion: true,
                label: 'Kode tautan ${code.split('').join(' ')}',
                child: ExcludeSemantics(
                  child: SelectableText(
                    code,
                    textAlign: TextAlign.center,
                    style: theme.textTheme.headlineMedium?.copyWith(
                      fontWeight: FontWeight.w900,
                      letterSpacing: 3,
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 4),
              Text(
                seconds > 0
                    ? 'Berlaku sekitar $timeText'
                    : 'Kode ini mungkin sudah kedaluwarsa',
                style: theme.textTheme.bodySmall,
              ),
              const SizedBox(height: 10),
              OutlinedButton.icon(
                onPressed: onCopy,
                icon: const Icon(Icons.copy_outlined),
                label: const Text('Salin kode'),
              ),
            ],
          ),
        ),
        const SizedBox(height: 14),
        Text(
          'Di WhatsApp nomor tersebut:\n'
          '1. Ketuk notifikasi permintaan kode, atau buka Setelan > Perangkat tertaut > Tautkan perangkat.\n'
          '2. Ketuk "Tautkan dengan nomor telepon".\n'
          '3. Tempel atau ketik kodenya.',
          style: theme.textTheme.bodyMedium,
        ),
        const SizedBox(height: 10),
        TextButton(onPressed: onCancel, child: const Text('Batal')),
      ],
    );
  }
}

class _Notice extends StatelessWidget {
  const _Notice({required this.text, required this.error});

  final String text;
  final bool error;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Semantics(
      liveRegion: true,
      child: Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: error ? scheme.errorContainer : scheme.secondaryContainer,
          borderRadius: BorderRadius.circular(16),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Icon(
              error ? Icons.error_outline : Icons.info_outline,
              color: error
                  ? scheme.onErrorContainer
                  : scheme.onSecondaryContainer,
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                text,
                style: TextStyle(
                  color: error
                      ? scheme.onErrorContainer
                      : scheme.onSecondaryContainer,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _RiskCard extends StatelessWidget {
  const _RiskCard();

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: scheme.tertiaryContainer,
        borderRadius: BorderRadius.circular(18),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(Icons.warning_amber_outlined, color: scheme.onTertiaryContainer),
          const SizedBox(width: 12),
          Expanded(
            child: Text(
              'Nomor kamu, tanggung jawab kamu. Fitur ini memakai koneksi WhatsApp tidak resmi, jadi nomor bisa dikeluarkan atau dibatasi, terutama nomor baru. Biarkan notifikasi tetap tampil selama mengirim. Data login hanya tersimpan di ponsel ini.',
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                color: scheme.onTertiaryContainer,
                height: 1.4,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
