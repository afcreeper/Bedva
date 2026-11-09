extends Node
## Profile-scoped .cbmod package manager. It validates metadata and stores packages unchanged.
const MANIFEST := "manifest.json"
var _logs: Array[String] = []

func _ready() -> void:
	_ensure_dirs()
	_log("Profile-aware mod manager started.")

func _mods_dir() -> String:
	return ProfileManager.get_active_profile_dir().path_join("mods")

func _enabled_file() -> String:
	return ProfileManager.get_active_profile_dir().path_join("enabled.cfg")

func _ensure_dirs() -> void:
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(_mods_dir()))

func import_mod(path: String) -> Dictionary:
	if path.get_extension().to_lower() != "cbmod":
		return _fail("Only .cbmod packages are supported.")
	var checked := _read_manifest(path)
	if not checked.ok:
		return _fail(checked.error)
	var manifest: Dictionary = checked.manifest
	var source := FileAccess.open(path, FileAccess.READ)
	if source == null:
		return _fail("Could not read selected package.")
	var bytes := source.get_buffer(source.get_length())
	source.close()
	var output := FileAccess.open(_mods_dir().path_join(str(manifest.id) + ".cbmod"), FileAccess.WRITE)
	if output == null:
		return _fail("Could not save package in active profile.")
	output.store_buffer(bytes)
	output.close()
	_log("Imported %s into profile %s." % [manifest.get("name", manifest.id), ProfileManager.get_active_profile_id()])
	return {"ok": true, "manifest": manifest}

func get_installed_mods() -> Array[Dictionary]:
	_ensure_dirs()
	var result: Array[Dictionary] = []
	for filename in DirAccess.get_files_at(_mods_dir()):
		if not filename.to_lower().ends_with(".cbmod"):
			continue
		var parsed := _read_manifest(_mods_dir().path_join(filename))
		if not parsed.ok:
			_log("Skipped invalid package %s: %s" % [filename, parsed.error])
			continue
		var manifest: Dictionary = parsed.manifest
		manifest["enabled"] = is_enabled(str(manifest.id))
		result.append(manifest)
	result.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return str(a.get("name", a.get("id", ""))).to_lower() < str(b.get("name", b.get("id", ""))).to_lower())
	return result

func set_enabled(id: String, enabled: bool) -> bool:
	var config := ConfigFile.new()
	config.load(_enabled_file())
	config.set_value("mods", id, enabled)
	if config.save(_enabled_file()) != OK:
		_log("Could not save enabled state for %s." % id)
		return false
	_log("%s %s in profile %s." % ["Enabled" if enabled else "Disabled", id, ProfileManager.get_active_profile_id()])
	return true

func is_enabled(id: String) -> bool:
	var config := ConfigFile.new()
	config.load(_enabled_file())
	return config.get_value("mods", id, false) == true

func get_logs() -> Array[String]:
	return _logs.duplicate()

func _read_manifest(path: String) -> Dictionary:
	var reader := ZIPReader.new()
	if reader.open(path) != OK:
		return {"ok": false, "error": "Package is not a readable ZIP archive."}
	if not reader.get_files().has(MANIFEST):
		reader.close()
		return {"ok": false, "error": "Package is missing root-level manifest.json."}
	var bytes := reader.read_file(MANIFEST)
	reader.close()
	var parsed: Variant = JSON.parse_string(bytes.get_string_from_utf8())
	if not parsed is Dictionary:
		return {"ok": false, "error": "manifest.json must contain a JSON object."}
	var manifest: Dictionary = parsed
	for key in ["id", "name", "version"]:
		if not manifest.has(key) or str(manifest[key]).strip_edges().is_empty():
			return {"ok": false, "error": "Manifest is missing required field: %s." % key}
	if not _valid_id(str(manifest.id)):
		return {"ok": false, "error": "Mod id may contain only lowercase letters, numbers, dots, underscores, and hyphens."}
	return {"ok": true, "manifest": manifest}

func _valid_id(value: String) -> bool:
	if value.is_empty() or value != value.to_lower():
		return false
	for c in value:
		if not c in "abcdefghijklmnopqrstuvwxyz0123456789._-":
			return false
	return true

func _fail(message: String) -> Dictionary:
	_log("Error: " + message)
	return {"ok": false, "error": message}

func _log(message: String) -> void:
	_logs.append("[%s] %s" % [Time.get_datetime_string_from_system(), message])
	if _logs.size() > 200:
		_logs.pop_front()
