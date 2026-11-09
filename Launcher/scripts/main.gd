extends Control

const PAGE_NAMES := ["Home", "Mods", "Settings", "Logs"]

var page_title: Label
var page_description: Label
var page_content: VBoxContainer
var package_picker: FileDialog


func _ready() -> void:
	_build_interface()
	_show_page("Home")


func _build_interface() -> void:
	set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)

	var background := ColorRect.new()
	background.color = Color("#10141d")
	background.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(background)

	var margin := MarginContainer.new()
	margin.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	margin.add_theme_constant_override("margin_left", 28)
	margin.add_theme_constant_override("margin_top", 32)
	margin.add_theme_constant_override("margin_right", 28)
	margin.add_theme_constant_override("margin_bottom", 28)
	add_child(margin)

	var layout := VBoxContainer.new()
	layout.add_theme_constant_override("separation", 16)
	margin.add_child(layout)

	var heading := Label.new()
	heading.text = "CBLoader"
	heading.add_theme_font_size_override("font_size", 36)
	heading.add_theme_color_override("font_color", Color("#f3f6ff"))
	layout.add_child(heading)

	var subtitle := Label.new()
	subtitle.text = "Minecraft Bedrock • Android"
	subtitle.add_theme_color_override("font_color", Color("#aab5ca"))
	layout.add_child(subtitle)

	var navigation := HBoxContainer.new()
	navigation.add_theme_constant_override("separation", 8)
	layout.add_child(navigation)

	for page_name in PAGE_NAMES:
		var button := Button.new()
		button.text = page_name
		button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		button.pressed.connect(_show_page.bind(page_name))
		navigation.add_child(button)

	layout.add_child(HSeparator.new())

	page_title = Label.new()
	page_title.add_theme_font_size_override("font_size", 26)
	page_title.add_theme_color_override("font_color", Color("#f3f6ff"))
	layout.add_child(page_title)

	page_description = Label.new()
	page_description.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	page_description.add_theme_color_override("font_color", Color("#aab5ca"))
	layout.add_child(page_description)

	page_content = VBoxContainer.new()
	page_content.add_theme_constant_override("separation", 12)
	layout.add_child(page_content)

	var spacer := Control.new()
	spacer.size_flags_vertical = Control.SIZE_EXPAND_FILL
	layout.add_child(spacer)

	var footer := Label.new()
	footer.text = "Package manager prototype • Native runtime not connected"
	footer.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	footer.add_theme_color_override("font_color", Color("#78849a"))
	layout.add_child(footer)

	package_picker = FileDialog.new()
	package_picker.title = "Import CBLoader Mod"
	package_picker.file_mode = FileDialog.FILE_MODE_OPEN_FILE
	package_picker.access = FileDialog.ACCESS_FILESYSTEM
	package_picker.filters = PackedStringArray(["*.cbmod ; CBLoader Mod Package"])
	package_picker.file_selected.connect(_on_package_selected)
	add_child(package_picker)


func _show_page(page_name: String) -> void:
	page_title.text = page_name
	page_description.text = ""
	for child in page_content.get_children():
		child.queue_free()

	match page_name:
		"Home":
			page_description.text = "Manage your CBLoader mod packages."
			_add_info_card("CBLoader is ready", "The launcher interface and .cbmod package manager are connected.")
			_add_info_card("Current capability", "Import packages, inspect their manifests, and save enabled or disabled states.")
			_add_info_card("Runtime status", "Minecraft Bedrock native mod execution is not implemented in this prototype.")
		"Mods":
			_show_mods_page()
		"Settings":
			page_description.text = "Launcher preferences."
			_add_info_card("Storage", "Imported .cbmod packages are stored inside this app's user data directory.")
			_add_info_card("Compatibility", "Only package metadata is read. Native libraries inside mods are not executed.")
		"Logs":
			_show_logs_page()


func _show_mods_page() -> void:
	page_description.text = "Import .cbmod packages and manage their enabled state."

	var import_button := Button.new()
	import_button.text = "＋  Import .cbmod"
	import_button.custom_minimum_size.y = 48
	import_button.pressed.connect(func() -> void:
		package_picker.popup_centered_ratio(0.85)
	)
	page_content.add_child(import_button)

	var mods := ModManager.get_installed_mods()
	if mods.is_empty():
		_add_info_card("No mods installed", "Tap Import .cbmod to select a package. Each package must contain a root-level manifest.json.")
		return

	for mod in mods:
		_add_mod_card(mod)


func _add_mod_card(mod: Dictionary) -> void:
	var panel := PanelContainer.new()
	var card := VBoxContainer.new()
	card.add_theme_constant_override("separation", 8)
	panel.add_child(card)

	var name_label := Label.new()
	name_label.text = str(mod.get("name", mod.get("id", "Unknown mod")))
	name_label.add_theme_font_size_override("font_size", 19)
	name_label.add_theme_color_override("font_color", Color("#f3f6ff"))
	card.add_child(name_label)

	var details := Label.new()
	details.text = "v%s  •  %s  •  %s" % [
		str(mod.get("version", "?")),
		str(mod.get("author", "Unknown author")),
		str(mod.get("id", "unknown"))
	]
	details.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	details.add_theme_color_override("font_color", Color("#aab5ca"))
	card.add_child(details)

	var description := Label.new()
	description.text = str(mod.get("description", "No description provided."))
	description.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	description.add_theme_color_override("font_color", Color("#c2ccdc"))
	card.add_child(description)

	var toggle := CheckButton.new()
	toggle.text = "Enabled (saved state only)"
	toggle.button_pressed = bool(mod.get("enabled", false))
	var mod_id := str(mod.get("id", ""))
	toggle.toggled.connect(func(is_enabled: bool) -> void:
		ModManager.set_enabled(mod_id, is_enabled)
	)
	card.add_child(toggle)

	page_content.add_child(panel)


func _show_logs_page() -> void:
	page_description.text = "Recent messages from the launcher and mod manager."
	var logs := ModManager.get_logs()
	if logs.is_empty():
		_add_info_card("No log entries", "Launcher messages will appear here.")
		return
	for entry in logs:
		var line := Label.new()
		line.text = entry
		line.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		line.add_theme_color_override("font_color", Color("#c2ccdc"))
		page_content.add_child(line)


func _on_package_selected(path: String) -> void:
	var result := ModManager.import_mod(path)
	_show_page("Mods")
	if not result.ok:
		page_description.text = "Import failed: " + str(result.error)
	else:
		page_description.text = "Imported %s successfully." % str(result.manifest.get("name", result.manifest.id))


func _add_info_card(title_text: String, body_text: String) -> void:
	var panel := PanelContainer.new()
	var card_layout := VBoxContainer.new()
	card_layout.add_theme_constant_override("separation", 8)
	panel.add_child(card_layout)

	var title_label := Label.new()
	title_label.text = title_text
	title_label.add_theme_font_size_override("font_size", 18)
	title_label.add_theme_color_override("font_color", Color("#f3f6ff"))
	card_layout.add_child(title_label)

	var body_label := Label.new()
	body_label.text = body_text
	body_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	body_label.add_theme_color_override("font_color", Color("#c2ccdc"))
	card_layout.add_child(body_label)

	page_content.add_child(panel)
