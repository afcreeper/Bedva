extends Node
## CBLoader-owned profile storage. Not a separate Minecraft instance yet.

const ROOT := "user://profiles"
const INDEX := "user://profiles/profiles.cfg"
const DEFAULT_ID := "default"
var profiles: Dictionary = {}
var active_id := DEFAULT_ID

func _ready() -> void:
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(ROOT))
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
	_ensure_dirs(active_id)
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
	return ROOT.path_join(active_id)

func create_profile(display_name: String) -> Dictionary:
	var name := display_name.strip_edges()
	if name.is_empty() or name.length() > 32:
		return {"ok": false, "error": "Profile name must be 1–32 characters."}
	var id := _make_id(name)
	if id.is_empty() or profiles.has(id):
		return {"ok": false, "error": "That profile name is invalid or already exists."}
	profiles[id] = {"name": name}
	_ensure_dirs(id)
	_save()
	return {"ok": true, "id": id}

func select_profile(id: String) -> bool:
	if not profiles.has(id):
		return false
	active_id = id
	_ensure_dirs(id)
	_save()
	return true

func _make_id(value: String) -> String:
	var result := ""
	for c in value.to_lower().replace(" ", "-"):
		if c in "abcdefghijklmnopqrstuvwxyz0123456789-_":
			result += c
	return result

func _ensure_dirs(id: String) -> void:
	for folder in ["mods", "runtime-data"]:
		var path := ROOT.path_join(id).path_join(folder)
		DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(path))

func _save() -> void:
	var config := ConfigFile.new()
	config.set_value("state", "active", active_id)
	config.set_value("profiles", "items", profiles)
	config.save(INDEX)
