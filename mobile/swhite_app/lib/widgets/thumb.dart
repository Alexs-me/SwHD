import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../services/swhite_service.dart';

/// Gambar kecil untuk foto atau video.
class MediaThumb extends StatefulWidget {
  const MediaThumb({super.key, required this.uri, required this.video, this.size = 56});
  final String uri;
  final bool video;
  final double size;

  @override
  State<MediaThumb> createState() => _MediaThumbState();
}

class _MediaThumbState extends State<MediaThumb> {
  late final Future<Uint8List?> _bytes = Swhite.call<Uint8List>('thumbnail', {
    'uri': widget.uri,
    'video': widget.video,
    'size': 200,
  }).catchError((Object _) => null);

  @override
  Widget build(BuildContext context) => ClipRRect(
    borderRadius: BorderRadius.circular(12),
    child: Container(
      width: widget.size,
      height: widget.size,
      color: const Color(0x442B5947),
      child: FutureBuilder<Uint8List?>(
        future: _bytes,
        builder: (_, snap) => snap.data == null
            ? Icon(widget.video ? Icons.movie_outlined : Icons.image_outlined)
            : Image.memory(snap.data!, fit: BoxFit.cover),
      ),
    ),
  );
}
