extends Node
## Creates CBLoader's private games/CB directory and its .CM mod-data directory.
## This is app-private Godot storage, not the shared Minecraft games directory.

const ROOT := "user://games/CB"
const CM_ROOT := "user://games/CB/.CM"
const APP_FILE := "user://games/CB/CBLoader.cfg"
const INDEX := "user://games/CB/config/profiles.cfg"
const DEFAULT_ID := "default"
var profiles: Dictionary = {}
var active_id := DEFAULT_ID

func _ready() -> void:
	_ensure_app_dirs()
	_ensure_app_file()
	var config := ConfigFile.new()
	if config.load(INDEX) == OK:
		active_id = str(config.get_value("state", "active", DEFAULT_ID))
		var saved: Variant = config.get_value("profiles", "items", {})
		if saved is Dictionary:
			profiles = saved
	if profiles.is_empty():
		profiles[DEFAULT_ID] = {"name": "Default"}
	if not profiles.has(active_id):
		active_id = str(profiles.keys()[0])
	_ensure_profile_dirs(active_id)
	_save()

func get_profiles() -> Array[Dictionary]:
	var result: Array[Dictionary] = []
	for id in profiles:
		result.append({"id": str(id), "name": str(profiles[id].get("name", id)), "active": str(id) == active_id})
	result.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return str(a.id) < str(b.id))
	return result

func get_active_profile_id() -> String:
	return active_id

func get_active_profile_name() -> String:
	return str(profiles.get(active_id, {}).get("name", active_id))

func get_active_profile_dir() -> String:
	return CM_ROOT.path_join("profiles").path_join(active_id)

func get_mods_dir() -> String:
	return CM_ROOT.path_join("mods")

func create_profile(display_name: String) -> Dictionary:
	var name := display_name.strip_edges()
	if name.is_empty() or name.length() > 32:
		return {"ok": false, "error": "Profile name must be 1–32 characters."}
	var id := _make_id(name)
	if id.is_empty() or profiles.has(id):
		return {"ok": false, "error": "That profile name is invalid or already exists."}
	profiles[id] = {"name": name}
	_ensure_profile_dirs(id)
	_save()
	return {"ok": true, "id": id}

func select_profile(id: String) -> bool:
	if not profiles.has(id):
		return false
	active_id = id
	_ensure_profile_dirs(id)
	_save()
	return true

func _make_id(value: String) -> String:
	var result := ""
	for c in value.to_lower().replace(" ", "-"):
		if c in "abcdefghijklmnopqrstuvwxyz0123456789-_":
			result += c
	return result

func _ensure_app_dirs() -> void:
	for folder in [
		ROOT.path_join("config"),
		ROOT.path_join("cache"),
		ROOT.path_join("logs"),
		ROOT.path_join("runtime-data"),
		CM_ROOT.path_join("mods"),
		CM_ROOT.path_join("config"),
		CM_ROOT.path_join("profiles")
	]:
		DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(folder))

func _ensure_app_file() -> void:
	var app_config := ConfigFile.new()
	if app_config.load(APP_FILE) != OK:
		app_config.set_value("app", "name", "CBLoader")
		app_config.set_value("app", "data_layout", "games/CB")
		app_config.set_value("app", "cm_directory", "games/CB/.CM")
		app_config.set_value("app", "layout_version", 1)
		app_config.save(APP_FILE)

func _ensure_profile_dirs(id: String) -> void:
	var path := CM_ROOT.path_join("profiles").path_join(id)
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(path))

func _save() -> void:
	var config := ConfigFile.new()
	config.set_value("state", "active", active_id)
	config.set_value("profiles", "items", profiles)
	config.save(INDEX)
