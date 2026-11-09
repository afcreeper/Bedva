extends Node
## Starts the NXCraft game scene and keeps each profile's game data separate.

const GAME_SCENE := "res://nxcraft/scenes/nxcraft_world.tscn"
const LAUNCHER_SCENE := "res://scenes/main.tscn"

func get_status() -> Dictionary:
	return {
		"available": ResourceLoader.exists(GAME_SCENE),
		"state": "ready" if ResourceLoader.exists(GAME_SCENE) else "missing",
		"message": "NXCraft voxel prototype is included in this build."
	}

func prepare_active_profile() -> Dictionary:
	var profile_id := ProfileManager.get_active_profile_id()
	if profile_id.is_empty():
		return {"ok": false, "code": "PROFILE_MISSING", "error": "Select a profile before starting NXCraft."}
	var data_path := _profile_data_dir(profile_id)
	var absolute_path := ProjectSettings.globalize_path(data_path)
	var error := DirAccess.make_dir_recursive_absolute(absolute_path)
	if error != OK:
		return {"ok": false, "code": "DATA_DIRECTORY_FAILED", "error": "Could not create the NXCraft world-data directory."}
	return {"ok": true, "profile_id": profile_id, "data_directory": absolute_path}

func launch_active_profile() -> Dictionary:
	var prepared := prepare_active_profile()
	if not prepared.get("ok", false):
		return prepared
	if not ResourceLoader.exists(GAME_SCENE):
		return {"ok": false, "code": "NXCRAFT_SCENE_MISSING", "error": "NXCraft game scene is missing from this build."}
		
	var error := get_tree().change_scene_to_file(GAME_SCENE)
	if error != OK:
		return {"ok": false, "code": "SCENE_LAUNCH_FAILED", "error": "Godot could not open the NXCraft game scene (error %s)." % error}
	return {"ok": true, "profile_id": prepared.profile_id, "data_directory": prepared.data_directory}

func stop_runtime() -> Dictionary:
	var error := get_tree().change_scene_to_file(LAUNCHER_SCENE)
	if error != OK:
		return {"ok": false, "code": "RETURN_FAILED", "error": "Could not return to CBLoader (error %s)." % error}
	return {"ok": true}

func _profile_data_dir(profile_id: String) -> String:
	return "user://games/CB/NXCraft/profiles".path_join(profile_id)
