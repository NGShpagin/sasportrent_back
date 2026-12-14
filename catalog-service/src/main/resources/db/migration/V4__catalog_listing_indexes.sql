CREATE INDEX model_files_model_idx ON model_files (model_id, id);

CREATE INDEX models_active_category_name_idx ON models (category_id, name)
    WHERE deleted_at IS NULL;

CREATE INDEX model_pickup_points_available_idx ON model_pickup_points (pickup_point_id, model_id)
    WHERE is_available;
