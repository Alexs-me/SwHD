/// Encoding profiles. Must match `EncodingProfile` in LocalVideoProcessor.kt
/// (native).
///
/// Full-HD output matches the original WAstatus FFmpeg canvas: 1080x1920.
enum QualityProfile {
  hd29(
    id: 'hd29',
    label: '1080p HD',
    description: 'Kualitas terbaik · dipotong per 29 detik',
    width: 1080,
    height: 1920,
    clipSeconds: 29,
    crf: 23,
    maxRateKbps: 3800,
    bufferKbps: 5700,
  ),
  hd90(
    id: 'hd90',
    label: '1080p tanpa potong',
    description:
        'Satu klip sampai 90 detik (batas status)',
    width: 1080,
    height: 1920,
    clipSeconds: 89,
    crf: 23,
    maxRateKbps: 3800,
    bufferKbps: 5700,
    maxClipBytes: 60000000,
    note:
        'Butuh internet cepat. Tiap klip bisa sekitar 45 MB, sebaiknya pakai Wi-Fi.',
  ),
  long59(
    id: 'long59',
    label: '720p klip panjang',
    description: 'Potongan lebih sedikit · sampai 59 detik',
    width: 720,
    height: 1280,
    clipSeconds: 59,
    crf: 24,
    maxRateKbps: 2200,
    bufferKbps: 3300,
  ),

  /// Photos: each becomes a 5-second 1080p video. Chosen automatically when
  /// the user picks photos; never shown as a quality option.
  photo5(
    id: 'photo5',
    label: 'Klip foto',
    description: 'Tiap foto jadi video 1080p 5 detik',
    width: 1080,
    height: 1920,
    clipSeconds: 5,
    crf: 18,
    maxRateKbps: 3800,
    bufferKbps: 5700,
    isPhoto: true,
  );

  const QualityProfile({
    required this.id,
    required this.label,
    required this.description,
    required this.width,
    required this.height,
    required this.clipSeconds,
    required this.crf,
    required this.maxRateKbps,
    required this.bufferKbps,
    this.maxClipBytes = 15800000,
    this.isPhoto = false,
    this.note,
  });

  final String id;
  final String label;
  final String description;
  final int width;
  final int height;
  final int clipSeconds;
  final int crf;
  final int maxRateKbps;
  final int bufferKbps;

  /// Largest finished clip this profile may upload.
  final int maxClipBytes;
  final bool isPhoto;

  /// A caution shown under the option, if any.
  final String? note;

  /// Pilihan untuk video, sesuai urutan tampil.
  static List<QualityProfile> get videoProfiles =>
      values.where((profile) => !profile.isPhoto).toList(growable: false);

  static QualityProfile fromId(String value) => values.firstWhere(
    (profile) => profile.id == value,
    orElse: () => QualityProfile.hd29,
  );
}
