extends Node3D
## First NXCraft world prototype: a small, generated block landscape.

const WORLD_RADIUS := 16
const BLOCK_SIZE := 1.0

func _ready() -> void:
	_build_world()

func _build_world() -> void:
	var block_mesh := BoxMesh.new()
	block_mesh.size = Vector3.ONE * BLOCK_SIZE
	var material := StandardMaterial3D.new()
	material.albedo_color = Color("#72a84b")
	block_mesh.material = material

	var multimesh := MultiMesh.new()
	multimesh.transform_format = MultiMesh.TRANSFORM_3D
	multimesh.mesh = block_mesh
	multimesh.instance_count = (WORLD_RADIUS * 2 + 1) ** 2
	var index := 0
	for x in range(-WORLD_RADIUS, WORLD_RADIUS + 1):
		for z in range(-WORLD_RADIUS, WORLD_RADIUS + 1):
			multimesh.set_instance_transform(index, Transform3D(Basis.IDENTITY, Vector3(x, -0.5, z)))
			index += 1

	var terrain := MultiMeshInstance3D.new()
	terrain.name = "GrassBlocks"
	terrain.multimesh = multimesh
	add_child(terrain)

	var body := StaticBody3D.new()
	body.name = "TerrainCollision"
	var collision := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = Vector3(WORLD_RADIUS * 2 + 1, 1.0, WORLD_RADIUS * 2 + 1)
	collision.shape = shape
	collision.position = Vector3(0, -0.5, 0)
	body.add_child(collision)
	add_child(body)

	var environment := WorldEnvironment.new()
	var env := Environment.new()
	env.background_mode = Environment.BG_SKY
	env.sky = Sky.new()
	env.sky.sky_material = ProceduralSkyMaterial.new()
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.ambient_light_energy = 0.65
	environment.environment = env
	add_child(environment)
