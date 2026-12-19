extends RefCounted
class_name RonRules

const ROUNDS := 8
const BASE_HP := 24
const SHIELD_CAP := 6
const INFANTRY_CAP := 6
const CP_MAX := 5

static func clamp_int(value: int, low: int, high: int) -> int:
	return maxi(low, mini(high, value))

static func master_d6(unit: String, face: int, support_choice: String = "CP") -> Dictionary:
	if face < 1 or face > 6:
		return {}
	var out := {"armor_damage": 0, "direct_damage": 0, "shield": 0, "infantry": 0, "cp": 0, "ally": 0, "label": ""}
	match unit:
		"INFANTRY":
			match face:
				1: out.shield = 1; out.label = "Recon"
				2: out.infantry = 1; out.label = "Mobilize"
				3: out.shield = 2; out.label = "Fortify"
				4: out.armor_damage = 2; out.label = "Push"
				5: out.armor_damage = 3; out.label = "Fire Order"
				6: out.infantry = 2; out.ally = 1; out.label = "Reinforce"
		"ARMOR":
			match face:
				1: out.shield = 1; out.label = "Maintenance"
				2: out.armor_damage = 1; out.shield = 1; out.label = "Advance"
				3: out.armor_damage = 2; out.label = "Breach"
				4: out.armor_damage = 3; out.label = "Volley"
				5: out.armor_damage = 4; out.label = "Heavy AP"
				6: out.armor_damage = 8; out.shield = -1; out.label = "Blitz"
		"SUPPORT":
			match face:
				1: out.cp = 1; out.label = "Logistics"
				2: out.label = "Medic"
				3:
					if support_choice == "SHIELD":
						out.shield = 1; out.label = "Supply Shield"
					else:
						out.cp = 1; out.label = "Supply CP"
				4: out.cp = 1; out.label = "Hub"
				5: out.direct_damage = 3; out.label = "Barrage"
				6: out.direct_damage = 4; out.ally = 1; out.cp = -1; out.label = "Grand Command"
		_:
			return {}
	return out

static func resolve_damage(defender: Dictionary, armor_damage: int, direct_damage: int, map_id: String, round_no: int) -> Dictionary:
	var armor := maxi(0, armor_damage)
	var direct := maxi(0, direct_damage)
	if map_id == "mountain_pass":
		armor = maxi(0, armor - 1)
	var shield_loss: int = mini(int(defender.shield), armor)
	defender.shield -= shield_loss
	armor -= shield_loss
	var infantry_loss: int = mini(int(defender.infantry), armor)
	defender.infantry -= infantry_loss
	armor -= infantry_loss
	if round_no <= 2 and armor + direct > 5:
		var allowed_direct: int = mini(direct, 5)
		armor = mini(armor, maxi(0, 5 - allowed_direct))
		direct = allowed_direct
	var hp_loss: int = mini(int(defender.hp), armor + direct)
	defender.hp = maxi(0, int(defender.hp) - hp_loss)
	return {"shield_loss": shield_loss, "infantry_loss": infantry_loss, "hp_loss": hp_loss}
