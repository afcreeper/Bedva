extends Control

const PAGE_NAMES := ["Home", "Mods", "Settings", "Logs"]

var page_title: Label
var page_description: Label
var page_content: VBoxContainer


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
	layout.add_theme_constant_override("separation", 20)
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

	var divider := HSeparator.new()
	layout.add_child(divider)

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
	footer.text = "Early prototype • No native mod loading yet"
	footer.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	footer.add_theme_color_override("font_color", Color("#78849a"))
	layout.add_child(footer)


func _show_page(page_name: String) -> void:
	page_title.text = page_name
	page_description.text = ""
	for child in page_content.get_children():
		child.queue_free()

	match page_name:
		"Home":
			page_description.text = "Welcome to CBLoader. This is the launcher interface prototype."
			_add_info_card("Project status", "The interface is being built. Native integration is a separate development stage.")
			_add_info_card("Next milestone", "Import a .cbmod package and read its manifest.")
		"Mods":
			page_description.text = "Your installed mod packages will appear here."
			_add_info_card("No mods installed", "Mod importing and package validation have not been implemented yet.")
		"Settings":
			page_description.text = "Launcher preferences will live here."
			_add_info_card("Coming later", "We will add appearance, storage, and compatibility settings.")
		"Logs":
			page_description.text = "Diagnostic messages from the launcher will appear here."
			_add_info_card("No log entries", "Logging has not been connected yet.")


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
