-- PostgreSQL does not index foreign keys by itself. These are read for every listing, chat and dashboard.
CREATE INDEX IF NOT EXISTS idx_property_images_property ON property_images(property_id);
CREATE INDEX IF NOT EXISTS idx_property_videos_property ON property_videos(property_id);
CREATE INDEX IF NOT EXISTS idx_property_tours_property ON property_360_tours(property_id);
CREATE INDEX IF NOT EXISTS idx_favorites_property ON favorites(property_id);
CREATE INDEX IF NOT EXISTS idx_conversations_student ON conversations(student_id);
CREATE INDEX IF NOT EXISTS idx_conversations_landlord ON conversations(landlord_id);
CREATE INDEX IF NOT EXISTS idx_messages_unread ON messages(conversation_id) WHERE NOT is_read;
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_property_views_user ON property_views(user_id, viewed_at DESC);

-- Newest listings that can be rented: the default search
CREATE INDEX IF NOT EXISTS idx_properties_open_newest ON properties(created_at DESC, id)
    WHERE is_active AND NOT is_deleted AND NOT admin_rejected;
CREATE INDEX IF NOT EXISTS idx_properties_location ON properties(latitude, longitude);
