extends Node
## .cm package manager. Packages are validated and stored unchanged.
const MANIFEST := "manifest.json"
var _logs: Array[String] = []

func _ready() -> void:
	_ensure_dirs()
	_log("CM mod manager started.")

func _mods_dir() -> String:
	return ProfileManager.get_mods_dir()

func _enabled_file() -> String:
	return ProfileManager.get_active_profile_dir().path_join("enabled.cfg")

func _ensure_dirs() -> void:
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(_mods_dir()))

func import_mod(path: String, allow_downgrade: bool = false) -> Dictionary:
	if path.get_extension().to_lower() != "cm":
		return _fail("UNSUPPORTED_FILE_TYPE", "Only .cm packages are supported.", path)
	var checked := _read_manifest(path)
	if not checked.ok:
		return _fail(checked.code, checked.error, path)
	var manifest: Dictionary = checked.manifest
	var uuid_owner := _find_installed_uuid(str(manifest.uuid))
	if not uuid_owner.is_empty() and str(uuid_owner.get("id", "")) != str(manifest.id):
		return _fail("UUID_ALREADY_USED", "UUID %s is already assigned to mod '%s'." % [manifest.uuid, uuid_owner.get("id", "unknown")], path, {"uuid": str(manifest.uuid), "existing_mod_id": str(uuid_owner.get("id", ""))})
	var dependency_check := check_dependencies(manifest)
	if not dependency_check.ok:
		return _fail("DEPENDENCY_ERROR", "Dependencies are not satisfied: %s" % str(dependency_check.errors), path, {"dependency_errors": dependency_check.errors})

	var destination := _mods_dir().path_join(str(manifest.id) + ".cm")
	var previous_version := ""
	var action := "installed"
	if FileAccess.file_exists(destination):
		var existing := _read_manifest(destination)
		if existing.ok:
			if str(existing.manifest.get("uuid", "")).to_lower() != str(manifest.uuid).to_lower():
				return _fail("MOD_UUID_CHANGED", "This mod ID is already installed with a different UUID. Keep the original UUID when updating a mod.", path, {"installed_uuid": str(existing.manifest.get("uuid", "")), "requested_uuid": str(manifest.uuid)})
			previous_version = str(existing.manifest.version)
			var comparison := _compare_versions(str(manifest.version), previous_version)
			if comparison < 0 and not allow_downgrade:
				return _fail("VERSION_DOWNGRADE", "Installed version %s is newer than %s. Downgrades are blocked by default." % [previous_version, manifest.version], path, {"installed_version": previous_version, "requested_version": str(manifest.version)})
			if comparison > 0:
				action = "updated"
			else:
				action = "reinstalled"
		else:
			return _fail("INSTALLED_PACKAGE_INVALID", "An existing package with this ID is invalid; remove or repair it before replacing it.", destination, {"mod_id": str(manifest.id)})

	var source := FileAccess.open(path, FileAccess.READ)
	if source == null:
		return _fail("SOURCE_READ_FAILED", "Could not read selected package.", path)
	var bytes := source.get_buffer(source.get_length())
	source.close()
	var output := FileAccess.open(destination, FileAccess.WRITE)
	if output == null:
		return _fail("PACKAGE_WRITE_FAILED", "Could not save package in the CM mods directory.", destination)
	output.store_buffer(bytes)
	output.close()
	_log("%s %s %s." % [action.capitalize(), manifest.get("name", manifest.id), manifest.version])
	return {"ok": true, "manifest": manifest, "action": action, "previous_version": previous_version}

func get_installed_mods() -> Array[Dictionary]:
	_ensure_dirs()
	var result: Array[Dictionary] = []
	for filename in DirAccess.get_files_at(_mods_dir()):
		if not filename.to_lower().ends_with(".cm"):
			continue
		var parsed := _read_manifest(_mods_dir().path_join(filename))
		if not parsed.ok:
			_log("Skipped invalid package %s [%s]: %s" % [filename, parsed.code, parsed.error])
			continue
		var manifest: Dictionary = parsed.manifest
		manifest["enabled"] = is_enabled(str(manifest.id))
		manifest["dependencies_satisfied"] = check_dependencies(manifest).ok
		result.append(manifest)
	result.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return str(a.get("name", a.get("id", ""))).to_lower() < str(b.get("name", b.get("id", ""))).to_lower())
	return result

## Dependencies use a manifest object mapping mod IDs to minimum required versions.
## Example: "dependencies": {"example.library": "1.2.0"}
func check_dependencies(manifest: Dictionary) -> Dictionary:
	var dependencies: Variant = manifest.get("dependencies", {})
	if not dependencies is Dictionary:
		return {"ok": false, "errors": ["manifest.dependencies must be an object mapping mod IDs to minimum versions."]}
	var errors: Array[String] = []
	for dependency_id in dependencies.keys():
		var required_version := str(dependencies[dependency_id])
		if not _valid_id(str(dependency_id)):
			errors.append("Invalid dependency ID '%s'." % dependency_id)
			continue
		if not _valid_version(required_version):
			errors.append("Dependency '%s' has invalid minimum version '%s'." % [dependency_id, required_version])
			continue
		var installed := _find_installed_manifest(str(dependency_id))
		if installed.is_empty():
			errors.append("Missing dependency '%s' (requires %s or newer)." % [dependency_id, required_version])
		elif _compare_versions(str(installed.version), required_version) < 0:
			errors.append("Dependency '%s' is version %s; version %s or newer is required." % [dependency_id, installed.version, required_version])
	return {"ok": errors.is_empty(), "errors": errors}

func _find_installed_uuid(uuid: String) -> Dictionary:
	for filename in DirAccess.get_files_at(_mods_dir()):
		if not filename.to_lower().ends_with(".cm"):
			continue
		var parsed := _read_manifest(_mods_dir().path_join(filename))
		if parsed.ok and str(parsed.manifest.get("uuid", "")).to_lower() == uuid.to_lower():
			return parsed.manifest
	return {}

func _find_installed_manifest(id: String) -> Dictionary:
	var package_path := _mods_dir().path_join(id + ".cm")
	if not FileAccess.file_exists(package_path):
		return {}
	var parsed := _read_manifest(package_path)
	return parsed.manifest if parsed.ok else {}

func set_enabled(id: String, enabled: bool) -> bool:
	var config := ConfigFile.new()
	config.load(_enabled_file())
	config.set_value("mods", id, enabled)
	if config.save(_enabled_file()) != OK:
		_log("Error [PROFILE_SAVE_FAILED]: Could not save enabled state for %s." % id)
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
	var open_error := reader.open(path)
	if open_error != OK:
		return {"ok": false, "code": "INVALID_ARCHIVE", "error": "File is not a readable .cm ZIP archive (error %s)." % error_string(open_error)}
	if not reader.get_files().has(MANIFEST):
		reader.close()
		return {"ok": false, "code": "MANIFEST_NOT_FOUND", "error": "Package is missing root-level manifest.json. Place it at the archive root, not inside a subfolder."}
	var bytes := reader.read_file(MANIFEST)
	reader.close()
	if bytes.is_empty():
		return {"ok": false, "code": "MANIFEST_EMPTY", "error": "manifest.json is empty or could not be read."}
	var parsed: Variant = JSON.parse_string(bytes.get_string_from_utf8())
	if not parsed is Dictionary:
		return {"ok": false, "code": "MANIFEST_JSON_INVALID", "error": "manifest.json must contain a valid JSON object."}
	var manifest: Dictionary = parsed
	for key in ["id", "name", "version"]:
		if not manifest.has(key) or str(manifest[key]).strip_edges().is_empty():
			return {"ok": false, "code": "MANIFEST_FIELD_MISSING", "error": "Manifest is missing required field '%s'." % key}
	if manifest.has("description") and not manifest.description is String:
		return {"ok": false, "code": "INVALID_DESCRIPTION", "error": "manifest.description must be a string."}
	if not manifest.has("uuid") or str(manifest.uuid).strip_edges().is_empty():
		return {"ok": false, "code": "MANIFEST_UUID_MISSING", "error": "Manifest is missing required field 'uuid'."}
	if not _valid_uuid(str(manifest.uuid)):
		return {"ok": false, "code": "INVALID_MOD_UUID", "error": "UUID '%s' must use the standard 8-4-4-4-12 hexadecimal format." % manifest.uuid}
	if not _valid_id(str(manifest.id)):
		return {"ok": false, "code": "INVALID_MOD_ID", "error": "Mod ID '%s' must use lowercase letters, numbers, dots, underscores, or hyphens." % manifest.id}
	if not _valid_version(str(manifest.version)):
		return {"ok": false, "code": "INVALID_VERSION", "error": "Version '%s' must use numeric dot-separated parts, such as 1.0 or 1.2.3." % manifest.version}
	if manifest.has("dependencies") and not manifest.dependencies is Dictionary:
		return {"ok": false, "code": "INVALID_DEPENDENCIES", "error": "manifest.dependencies must be an object mapping mod IDs to minimum versions."}
	return {"ok": true, "manifest": manifest}

func _valid_id(value: String) -> bool:
	if value.is_empty() or value != value.to_lower():
		return false
	for c in value:
		if not c in "abcdefghijklmnopqrstuvwxyz0123456789._-":
			return false
	return true

func _valid_uuid(value: String) -> bool:
	var parts := value.split("-")
	if parts.size() != 5:
		return false
	var lengths := [8, 4, 4, 4, 12]
	for i in range(parts.size()):
		if parts[i].length() != lengths[i]:
			return false
		for c in parts[i].to_lower():
			if not c in "0123456789abcdef":
				return false
	return true

func _valid_version(value: String) -> bool:
	if value.is_empty():
		return false
	for part in value.split("."):
		if part.is_empty() or not part.is_valid_int() or int(part) < 0:
			return false
	return true

## Returns -1 when left is older, 0 when equal, and 1 when newer.
func _compare_versions(left: String, right: String) -> int:
	var a := left.split(".")
	var b := right.split(".")
	var count: int = max(a.size(), b.size())
	for i in range(count):
		var av: int = int(a[i]) if i < a.size() else 0
		var bv: int = int(b[i]) if i < b.size() else 0
		if av < bv:
			return -1
		if av > bv:
			return 1
	return 0

func _fail(code: String, message: String, source: String = "", details: Dictionary = {}) -> Dictionary:
	_log("Error [%s]: %s" % [code, message])
	var result := {"ok": false, "code": code, "error": message}
	if not source.is_empty():
		result["source"] = source
	for key in details:
		result[key] = details[key]
	return result

func _log(message: String) -> void:
	_logs.append("[%s] %s" % [Time.get_datetime_string_from_system(), message])
	if _logs.size() > 200:
		_logs.pop_front()
