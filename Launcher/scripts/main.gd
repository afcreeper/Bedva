extends Control

const PAGE_NAMES := ["Home", "Mods", "Profiles", "Settings", "Logs"]
var page_title: Label
var page_description: Label
var page_content: VBoxContainer
var profile_input: LineEdit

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
	for pair in [["margin_left", 28], ["margin_top", 32], ["margin_right", 28], ["margin_bottom", 28]]:
		margin.add_theme_constant_override(pair[0], pair[1])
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
	subtitle.text = "NXCraft voxel game • Android prototype"
	subtitle.add_theme_color_override("font_color", Color("#aab5ca"))
	layout.add_child(subtitle)
	var navigation := HBoxContainer.new()
	navigation.add_theme_constant_override("separation", 8)
	layout.add_child(navigation)
	for name in PAGE_NAMES:
		var button := Button.new()
		button.text = name
		button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		button.pressed.connect(_show_page.bind(name))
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
	footer.text = "CBLoader • NXCraft standalone voxel runtime prototype"
	footer.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	footer.add_theme_color_override("font_color", Color("#78849a"))
	layout.add_child(footer)

func _show_page(name: String) -> void:
	page_title.text = name
	page_description.text = ""
	for child in page_content.get_children():
		child.queue_free()
	match name:
		"Home":
			page_description.text = "Launch your own voxel sandbox. NXCraft uses its own game scene and profile data, separate from Minecraft."
			var status: Dictionary = RuntimeManager.get_status()
			var launch_button := Button.new()
			launch_button.text = "Play NXCraft"
			launch_button.disabled = not bool(status.get("available", false))
			launch_button.pressed.connect(_launch_nxcraft)
			page_content.add_child(launch_button)
			_add_info("NXCraft", "A new standalone voxel game project. This is an early prototype, not the official Minecraft engine.")
			_add_info("Profile worlds", "NXCraft stores its data under games/CB/NXCraft/profiles/<profile-id>/.")
			_add_info("Creeper Mods", "The existing .cm package manager is retained. Runtime mod loading is not connected yet.")
		"Mods":
			_show_mods()
		"Profiles":
			_show_profiles()
		"Settings":
			page_description.text = "CBLoader and NXCraft storage settings."
			_add_info("App data", "games/CB/config, games/CB/cache, games/CB/logs, and games/CB/NXCraft.")
			_add_info("CM data", "games/CB/.CM/mods, games/CB/.CM/config, and games/CB/.CM/profiles.")
			_add_info("Storage", "These directories are inside CBLoader's app-private storage.")
		"Logs":
			page_description.text = "Recent launcher and package-manager messages."
			var logs := ModManager.get_logs()
			if logs.is_empty():
				_add_info("No log entries", "Launcher messages will appear here.")
			for entry in logs:
				var line := Label.new()
				line.text = entry
				line.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
				page_content.add_child(line)

func _launch_nxcraft() -> void:
	var result: Dictionary = RuntimeManager.launch_active_profile()
	if not result.get("ok", false):
		page_description.text = "Could not start NXCraft: %s" % str(result.get("error", "Unknown error."))

func _show_profiles() -> void:
	page_description.text = "Create and switch between NXCraft world-data profiles. Installed .cm files remain in the shared CM mods folder."
	profile_input = LineEdit.new()
	profile_input.placeholder_text = "New profile name"
	page_content.add_child(profile_input)
	var create := Button.new()
	create.text = "＋ Create profile"
	create.pressed.connect(_create_profile)
	page_content.add_child(create)
	for item in ProfileManager.get_profiles():
		var row := HBoxContainer.new()
		var label := Label.new()
		label.text = "%s (%s)" % [item.name, item.id]
		label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		row.add_child(label)
		var select := Button.new()
		select.text = "Active" if item.active else "Select"
		select.disabled = item.active
		select.pressed.connect(_select_profile.bind(str(item.id)))
		row.add_child(select)
		page_content.add_child(row)

func _create_profile() -> void:
	var result := ProfileManager.create_profile(profile_input.text)
	if not result.ok:
		page_description.text = str(result.error)
		return
	ProfileManager.select_profile(str(result.id))
	_show_page("Profiles")
	page_description.text = "Created and selected profile."

func _select_profile(id: String) -> void:
	if ProfileManager.select_profile(id):
		_show_page("Profiles")
		page_description.text = "Active profile changed."

func _show_mods() -> void:
	page_description.text = "Manage .cm packages in games/CB/.CM/mods/. They are stored unchanged."
	var picker_button := Button.new()
	picker_button.text = "＋ Import .cm"
	picker_button.pressed.connect(_pick_package)
	page_content.add_child(picker_button)
	var mods := ModManager.get_installed_mods()
	if mods.is_empty():
		_add_info("No mods installed", "Import a .cm package to add it to your collection.")
	for mod in mods:
		var panel := PanelContainer.new()
		var card := VBoxContainer.new()
		panel.add_child(card)
		var title := Label.new()
		title.text = str(mod.get("name", mod.get("id", "Unknown mod")))
		title.add_theme_font_size_override("font_size", 19)
		card.add_child(title)
		var description_text := str(mod.get("description", "")).strip_edges()
		if not description_text.is_empty():
			var description := Label.new()
			description.text = description_text
			description.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
			card.add_child(description)
		var details := Label.new()
		details.text = "v%s • %s • %s" % [str(mod.get("version", "?")), str(mod.get("author", "Unknown author")), str(mod.get("id", "unknown"))]
		details.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		card.add_child(details)
		var toggle := CheckButton.new()
		toggle.text = "Enabled (profile preference; runtime API pending)"
		toggle.button_pressed = bool(mod.get("enabled", false))
		toggle.toggled.connect(func(enabled: bool) -> void: ModManager.set_enabled(str(mod.get("id", "")), enabled))
		card.add_child(toggle)
		page_content.add_child(panel)

func _pick_package() -> void:
	var picker := FileDialog.new()
	picker.title = "Import Creeper Mod"
	picker.file_mode = FileDialog.FILE_MODE_OPEN_FILE
	picker.access = FileDialog.ACCESS_FILESYSTEM
	picker.filters = PackedStringArray(["*.cm ; Creeper Mod Package"])
	picker.file_selected.connect(_on_package_selected)
	add_child(picker)
	picker.popup_centered_ratio(0.85)

func _on_package_selected(path: String) -> void:
	var result := ModManager.import_mod(path)
	_show_page("Mods")
	if not result.ok:
		page_description.text = "Import failed: " + str(result.error)
	else:
		page_description.text = "Imported %s successfully." % str(result.manifest.get("name", result.manifest.id))

func _add_info(title_text: String, body_text: String) -> void:
	var panel := PanelContainer.new()
	var box := VBoxContainer.new()
	panel.add_child(box)
	var title := Label.new()
	title.text = title_text
	title.add_theme_font_size_override("font_size", 18)
	title.add_theme_color_override("font_color", Color("#f3f6ff"))
	box.add_child(title)
	var body := Label.new()
	body.text = body_text
	body.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	body.add_theme_color_override("font_color", Color("#c2ccdc"))
	box.add_child(body)
	page_content.add_child(panel)
