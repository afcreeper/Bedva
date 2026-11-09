extends Node
## Runtime orchestration boundary for a separately installed/supported Bedrock runtime.
## This does not contain or emulate the Minecraft game engine.

var _provider: Object = null
var _last_error := "No supported Bedrock runtime provider is installed."

func _ready() -> void:
	_prepare_data_root()

func register_provider(provider: Object) -> bool:
	if provider == null:
		_last_error = "Runtime provider is null."
		return false
	for method_name in ["get_runtime_status", "prepare_instance", "launch_instance", "stop_instance"]:
		if not provider.has_method(method_name):
			_last_error = "Runtime provider is missing required method: %s." % method_name
			return false
	_provider = provider
	_last_error = ""
	return true

func unregister_provider() -> void:
	_provider = null
	_last_error = "No supported Bedrock runtime provider is installed."

func is_available() -> bool:
	return _provider != null and str(_provider.call("get_runtime_status")) == "ready"

func get_status() -> Dictionary:
	if _provider == null:
		return {"available": false, "state": "unavailable", "message": _last_error}
	var provider_status: Variant = _provider.call("get_runtime_status")
	var state := str(provider_status)
	return {
		"available": state == "ready",
		"state": state,
		"message": "Bedrock runtime provider: %s" % state
	}

func prepare_active_profile() -> Dictionary:
	if _provider == null:
		return _failure("RUNTIME_PROVIDER_MISSING", _last_error)
	var profile_id := ProfileManager.get_active_profile_id()
	var data_dir := _profile_runtime_dir(profile_id)
	var result: Variant = _provider.call("prepare_instance", profile_id, data_dir)
	if result is Dictionary:
		return result
	return _failure("RUNTIME_PROVIDER_INVALID_RESPONSE", "Provider prepare_instance() must return a Dictionary.")

func launch_active_profile() -> Dictionary:
	if _provider == null:
		return _failure("RUNTIME_PROVIDER_MISSING", _last_error)
	if not is_available():
		return _failure("RUNTIME_NOT_READY", "The Bedrock runtime provider is not ready.")
	var prepared := prepare_active_profile()
	if not prepared.get("ok", false):
		return prepared
	var result: Variant = _provider.call("launch_instance", ProfileManager.get_active_profile_id())
	if result is Dictionary:
		return result
	return _failure("RUNTIME_PROVIDER_INVALID_RESPONSE", "Provider launch_instance() must return a Dictionary.")

func stop_runtime() -> Dictionary:
	if _provider == null:
		return _failure("RUNTIME_PROVIDER_MISSING", _last_error)
	var result: Variant = _provider.call("stop_instance")
	if result is Dictionary:
		return result
	return _failure("RUNTIME_PROVIDER_INVALID_RESPONSE", "Provider stop_instance() must return a Dictionary.")

func _prepare_data_root() -> void:
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path("user://games/CB/runtime-data"))

func _profile_runtime_dir(profile_id: String) -> String:
	var path := "user://games/CB/runtime-data/profiles".path_join(profile_id)
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path(path))
	return ProjectSettings.globalize_path(path)

func _failure(code: String, message: String) -> Dictionary:
	_last_error = message
	return {"ok": false, "code": code, "error": message}
