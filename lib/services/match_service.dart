import 'package:cloud_firestore/cloud_firestore.dart';
import '../utils/app_logger.dart';
class MatchService {
  static final MatchService _instance = MatchService._internal();
  factory MatchService() => _instance;
  MatchService._internal();

  final FirebaseFirestore _firestore = FirebaseFirestore.instance;
  Future<bool> likeUser({
    required String currentUserId,
    required String currentUserName,
    required String likedUserId,
    required String likedUserName,
  }) async {
    try {
      await _firestore
          .collection('users')
          .doc(currentUserId)
          .collection('likes')
          .doc(likedUserId)
          .set({
        'userId': likedUserId,
        'userName': likedUserName,
        'likedAt': FieldValue.serverTimestamp(),
      });
      final otherLike = await _firestore
          .collection('users')
          .doc(likedUserId)
          .collection('likes')
          .doc(currentUserId)
          .get();

      if (otherLike.exists) {
        final matchId = _generateMatchId(currentUserId, likedUserId);

        await _firestore.collection('matches').doc(matchId).set({
          'userId1': currentUserId,
          'userId2': likedUserId,
          'userName1': currentUserName,
          'userName2': likedUserName,
          'matchedAt': FieldValue.serverTimestamp(),
          'isActive': true,
        });

        return true;
      }

      return false;
    } catch (e) {
      AppLogger.error('MatchService: Error liking user: $e');
      rethrow;
    }
  }
  Future<void> passUser({
    required String currentUserId,
    required String passedUserId,
  }) async {
    try {
      await _firestore
          .collection('users')
          .doc(currentUserId)
          .collection('passes')
          .doc(passedUserId)
          .set({
        'userId': passedUserId,
        'passedAt': FieldValue.serverTimestamp(),
      });
    } catch (e) {
      AppLogger.error('MatchService: Error passing user: $e');
    }
  }
  String _generateMatchId(String uid1, String uid2) {
    final sorted = [uid1, uid2]..sort();
    return '${sorted[0]}_${sorted[1]}';
  }
}
