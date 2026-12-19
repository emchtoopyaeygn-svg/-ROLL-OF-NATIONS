extends Node3D

const Rules = preload("res://Scripts/rules.gd")
var rng := RandomNumberGenerator.new()
var p1 := {"name": "PLAYER", "hp": 24, "shield": 0, "infantry": 2, "cp": 2, "vp": 0}
var p2 := {"name": "AI OPPONENT", "hp": 24, "shield": 0, "infantry": 2, "cp": 2, "vp": 0}
var round_no := 1
var die_a := 3
var die_b := 4
var die_r := 5
var map_id := "steppe_plain"
var phase := "PLANNING"
var log_text := "Choose your dice, then submit your turn."
var game_over := false
var hud: VBoxContainer
var status_label: Label
var board_root: Node3D
var die_labels: Array[Label] = []

func _ready() -> void:
	rng.randomize()
	_build_world()
	_build_ui()
	_refresh()

func _build_world() -> void:
	var world_env := WorldEnvironment.new()
	var env := Environment.new()
	env.background_mode = Environment.BG_COLOR
	env.background_color = Color(0.035, 0.055, 0.085)
	env.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color = Color(0.65, 0.72, 0.82)
	env.ambient_light_energy = 0.8
	world_env.environment = env
	add_child(world_env)
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-55, -35, 0)
	sun.light_energy = 1.25
	add_child(sun)
	var camera := Camera3D.new()
	camera.position = Vector3(0, 13, 14)
	camera.rotation_degrees = Vector3(-48, 0, 0)
	camera.current = true
	add_child(camera)
	board_root = Node3D.new()
	board_root.name = "Battlefield"
	add_child(board_root)
	_add_box("Strategic board", Vector3(0, -0.35, 0), Vector3(13, 0.5, 7), Color(0.22, 0.30, 0.25))
	_add_box("Player base", Vector3(-4.7, 0.15, 0), Vector3(2.1, 0.8, 2.2), Color(0.18, 0.42, 0.78))
	_add_box("AI base", Vector3(4.7, 0.15, 0), Vector3(2.1, 0.8, 2.2), Color(0.72, 0.22, 0.18))
	_add_box("Central objective", Vector3(0, 0.12, 0), Vector3(1.5, 0.7, 1.5), Color(0.82, 0.68, 0.20))
	for i in range(3):
		_add_box("Player unit %d" % i, Vector3(-3.2 + i * 0.55, 0.2, 1.5), Vector3(0.45, 0.65, 0.45), Color(0.30, 0.62, 0.95))
		_add_box("AI unit %d" % i, Vector3(3.2 - i * 0.55, 0.2, -1.5), Vector3(0.45, 0.65, 0.45), Color(0.95, 0.40, 0.30))

func _add_box(label: String, pos: Vector3, size: Vector3, tint: Color) -> void:
	var body := StaticBody3D.new()
	body.name = label
	body.position = pos
	var mesh := MeshInstance3D.new()
	var shape := BoxMesh.new()
	shape.size = size
	mesh.mesh = shape
	var mat := StandardMaterial3D.new()
	mat.albedo_color = tint
	mat.roughness = 0.85
	mesh.material_override = mat
	body.add_child(mesh)
	var collision := CollisionShape3D.new()
	var box := BoxShape3D.new()
	box.size = size
	collision.shape = box
	body.add_child(collision)
	board_root.add_child(body)

func _build_ui() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	var panel := PanelContainer.new()
	panel.anchor_left = 0.02
	panel.anchor_top = 0.02
	panel.anchor_right = 0.43
	panel.anchor_bottom = 0.98
	layer.add_child(panel)
	var scroll := ScrollContainer.new()
	scroll.custom_minimum_size = Vector2(440, 0)
	panel.add_child(scroll)
	hud = VBoxContainer.new()
	hud.add_theme_constant_override("separation", 8)
	scroll.add_child(hud)
	var title := Label.new()
	title.text = "ROLL OF NATIONS  |  v0.1 Godot Prototype"
	title.add_theme_font_size_override("font_size", 23)
	hud.add_child(title)
	status_label = Label.new()
	status_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hud.add_child(status_label)
	_add_die_control("INFANTRY D6", "a")
	_add_die_control("ARMOR D6", "b")
	_add_die_control("RESERVE D6", "r")
	var submit := Button.new()
	submit.text = "SUBMIT TURN"
	submit.custom_minimum_size.y = 48
	submit.pressed.connect(_submit_turn)
	hud.add_child(submit)
	var restart := Button.new()
	restart.text = "NEW MATCH"
	restart.pressed.connect(_new_match)
	hud.add_child(restart)
	var note := Label.new()
	note.text = "Prototype: local single-player vs AI. Rules and UI are being migrated from the Unity source."
	note.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hud.add_child(note)

func _add_die_control(caption: String, slot: String) -> void:
	var row := HBoxContainer.new()
	hud.add_child(row)
	var label := Label.new()
	label.text = caption
	label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	row.add_child(label)
	var minus := Button.new()
	minus.text = "−"
	minus.pressed.connect(_change_die.bind(slot, -1))
	row.add_child(minus)
	var value := Label.new()
	value.custom_minimum_size.x = 30
	row.add_child(value)
	die_labels.append(value)
	var plus := Button.new()
	plus.text = "+"
	plus.pressed.connect(_change_die.bind(slot, 1))
	row.add_child(plus)

func _change_die(slot: String, delta: int) -> void:
	if game_over:
		return
	match slot:
		"a": die_a = wrapi(die_a - 1 + delta, 0, 6) + 1
		"b": die_b = wrapi(die_b - 1 + delta, 0, 6) + 1
		"r": die_r = wrapi(die_r - 1 + delta, 0, 6) + 1
	_refresh()

func _submit_turn() -> void:
	if game_over:
		return
	var player_attack := 0
	var player_direct := 0
	var player_log: Array[String] = []
	var dice := [{"unit":"INFANTRY", "face":die_a}, {"unit":"ARMOR", "face":die_b}, {"unit":"SUPPORT", "face":die_r}]
	for die in dice:
		var outcome: Dictionary = Rules.master_d6(die.unit, die.face)
		player_attack += int(outcome.armor_damage)
		player_direct += int(outcome.direct_damage)
		p1.shield = Rules.clamp_int(int(p1.shield) + int(outcome.shield), 0, Rules.SHIELD_CAP)
		p1.infantry = Rules.clamp_int(int(p1.infantry) + int(outcome.infantry), 0, Rules.INFANTRY_CAP)
		p1.cp = Rules.clamp_int(int(p1.cp) + int(outcome.cp), 0, Rules.CP_MAX)
		if die.unit == "SUPPORT" and die.face == 2:
			p1.hp = mini(24, int(p1.hp) + 2)
		player_log.append("%s %d: %s" % [die.unit, die.face, outcome.label])
	var ai_attack := 0
	var ai_direct := 0
	for unit in ["INFANTRY", "ARMOR", "SUPPORT"]:
		var face := rng.randi_range(1, 6)
		var outcome: Dictionary = Rules.master_d6(unit, face)
		ai_attack += int(outcome.armor_damage)
		ai_direct += int(outcome.direct_damage)
		p2.shield = Rules.clamp_int(int(p2.shield) + int(outcome.shield), 0, Rules.SHIELD_CAP)
		p2.infantry = Rules.clamp_int(int(p2.infantry) + int(outcome.infantry), 0, Rules.INFANTRY_CAP)
		p2.cp = Rules.clamp_int(int(p2.cp) + int(outcome.cp), 0, Rules.CP_MAX)
		if unit == "SUPPORT" and face == 2:
			p2.hp = mini(24, int(p2.hp) + 2)
	var p_report: Dictionary = Rules.resolve_damage(p2, player_attack, player_direct, map_id, round_no)
	var ai_report: Dictionary = Rules.resolve_damage(p1, ai_attack, ai_direct, map_id, round_no)
	log_text = "Your dice: %s\nYou dealt %d damage. AI dealt %d damage." % [", ".join(player_log), int(p_report.hp_loss), int(ai_report.hp_loss)]
	if int(p1.hp) <= 0 or int(p2.hp) <= 0 or round_no >= Rules.ROUNDS:
		game_over = true
		phase = "MATCH_END"
		if int(p1.hp) > int(p2.hp):
			log_text += "\nVICTORY!"
		elif int(p1.hp) < int(p2.hp):
			log_text += "\nDEFEAT."
		else:
			log_text += "\nDRAW."
	else:
		round_no += 1
	_refresh()

func _new_match() -> void:
	p1 = {"name":"PLAYER", "hp":24, "shield":0, "infantry":2, "cp":2, "vp":0}
	p2 = {"name":"AI OPPONENT", "hp":24, "shield":0, "infantry":2, "cp":2, "vp":0}
	round_no = 1
	phase = "PLANNING"
	game_over = false
	log_text = "Choose your dice, then submit your turn."
	_refresh()

func _refresh() -> void:
	if status_label == null:
		return
	if die_labels.size() >= 3:
		die_labels[0].text = str(die_a)
		die_labels[1].text = str(die_b)
		die_labels[2].text = str(die_r)
	status_label.text = "ROUND %d / %d  |  %s\n\nPLAYER  HP %d  SH %d  INF %d  CP %d\nAI       HP %d  SH %d  INF %d  CP %d\n\n%s" % [round_no, Rules.ROUNDS, phase, p1.hp, p1.shield, p1.infantry, p1.cp, p2.hp, p2.shield, p2.infantry, p2.cp, log_text]
