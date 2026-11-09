extends Node
## Handles .cbmod package discovery, validation, storage, and enable state.
## Native code inside packages is deliberately not executed by this manager.

const MODS_DIR := "user://mods"
const ENABLED_FILE := "user://mods/enabled.cfg"
const MANIFEST_NAME := "manifest.json"

var _logs: Array[String] = []


func _ready() -> void:
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(MODS_DIR))
	_log("CBLoader mod manager started.")


func import_mod(source_path: String) -> Dictionary:
	if source_path.get_extension().to_lower() != "cbmod":
		return _fail("Only .cbmod packages are supported.")

	var manifest_result := _read_manifest(source_path)
	if not manifest_result.ok:
		return _fail(manifest_result.error)

	var manifest: Dictionary = manifest_result.manifest
	var mod_id := str(manifest.id)
	var destination := MODS_DIR.path_join(mod_id + ".cbmod")
	var source := FileAccess.open(source_path, FileAccess.READ)
	if source == null:
		return _fail("Could not read the selected package.")

	var package_bytes := source.get_buffer(source.get_length())
	source.close()

	var output := FileAccess.open(destination, FileAccess.WRITE)
	if output == null:
		return _fail("Could not save the package in CBLoader storage.")
	output.store_buffer(package_bytes)
	output.close()

	_log("Imported %s (%s)." % [manifest.get("name", mod_id), mod_id])
	return {"ok": true, "manifest": manifest}


func get_installed_mods() -> Array[Dictionary]:
	var result: Array[Dictionary] = []
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(MODS_DIR))

	for file_name in DirAccess.get_files_at(MODS_DIR):
		if not file_name.to_lower().ends_with(".cbmod"):
			continue
		var package_path := MODS_DIR.path_join(file_name)
		var parsed := _read_manifest(package_path)
		if not parsed.ok:
			_log("Skipped invalid package %s: %s" % [file_name, parsed.error])
			continue
		var manifest: Dictionary = parsed.manifest
		manifest["enabled"] = is_enabled(str(manifest.id))
		manifest["file_name"] = file_name
		result.append(manifest)

	result.sort_custom(func(a: Dictionary, b: Dictionary) -> bool:
		return str(a.get("name", a.get("id", ""))).to_lower() < str(b.get("name", b.get("id", ""))).to_lower()
	)
	return result


func set_enabled(mod_id: String, enabled: bool) -> bool:
	var config := ConfigFile.new()
	config.load(ENABLED_FILE)
	config.set_value("mods", mod_id, enabled)
	var error := config.save(ENABLED_FILE)
	if error != OK:
		_log("Could not save enabled state for %s." % mod_id)
		return false
	_log("%s %s." % ["Enabled" if enabled else "Disabled", mod_id])
	return true


func is_enabled(mod_id: String) -> bool:
	var config := ConfigFile.new()
	config.load(ENABLED_FILE)
	return config.get_value("mods", mod_id, false) == true


func get_logs() -> Array[String]:
	return _logs.duplicate()


func _read_manifest(package_path: String) -> Dictionary:
	var reader := ZIPReader.new()
	var open_error := reader.open(package_path)
	if open_error != OK:
		return {"ok": false, "error": "Package is not a readable ZIP archive."}

	var files := reader.get_files()
	if not files.has(MANIFEST_NAME):
		reader.close()
		return {"ok": false, "error": "Package is missing root-level manifest.json."}

	var manifest_bytes := reader.read_file(MANIFEST_NAME)
	reader.close()
	var parsed: Variant = JSON.parse_string(manifest_bytes.get_string_from_utf8())
	if not parsed is Dictionary:
		return {"ok": false, "error": "manifest.json must contain a JSON object."}

	var manifest: Dictionary = parsed
	for required_key in ["id", "name", "version"]:
		if not manifest.has(required_key) or str(manifest[required_key]).strip_edges().is_empty():
			return {"ok": false, "error": "Manifest is missing required field: %s." % required_key}

	var mod_id := str(manifest.id)
	if not _is_valid_id(mod_id):
		return {"ok": false, "error": "Mod id may contain only lowercase letters, numbers, dots, underscores, and hyphens."}

	if not str(manifest.id).is_valid_identifier() and mod_id != mod_id.to_lower():
		return {"ok": false, "error": "Mod id must be lowercase."}

	return {"ok": true, "manifest": manifest}


func _is_valid_id(value: String) -> bool:
	if value.is_empty() or value != value.to_lower():
		return false
	for character in value:
		if not (character in "abcdefghijklmnopqrstuvwxyz0123456789._-"):
			return false
	return true


func _fail(message: String) -> Dictionary:
	_log("Error: " + message)
	return {"ok": false, "error": message}


func _log(message: String) -> void:
	var timestamp := Time.get_datetime_string_from_system()
	_logs.append("[%s] %s" % [timestamp, message])
	if _logs.size() > 200:
		_logs.pop_front()
