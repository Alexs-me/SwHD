import 'package:flutter/material.dart';

import 'page.dart';
import 'swhd_screen.dart';
import 'video_tool_screen.dart';

class StudioScreen extends StatelessWidget {
  const StudioScreen({super.key});

  void _push(BuildContext context, Widget page) =>
      Navigator.push(context, MaterialPageRoute<void>(builder: (_) => page));

  @override
  Widget build(BuildContext context) => SwhitePage(
    title: 'Studio',
    children: [
      const Padding(padding: EdgeInsets.only(bottom: 14), child: Text('Pilih tools yang kamu butuhkan')),
      MenuCard(icon: Icons.sync, title: 'Video Converter', subtitle: 'Ubah format video dengan mudah.', onTap: () => _push(context, const VideoToolScreen(compress: false))),
      MenuCard(icon: Icons.compress, title: 'Video Compressor', subtitle: 'Kecilkan ukuran video.', onTap: () => _push(context, const VideoToolScreen(compress: true))),
      MenuCard(icon: Icons.star_outline_rounded, title: 'SwHD', subtitle: 'Siapkan video HD untuk status.', onTap: () => _push(context, const SwhdScreen())),
    ],
  );
}
