extends Control

@onready var status: Label = $Status
@onready var http_request: HTTPRequest = $HTTPRequest

func _ready() -> void:
	http_request.request_completed.connect(_on_request_completed)
	var endpoint: String = ProjectSettings.get_setting("networking/server_url", "")
	if endpoint.is_empty():
		if OS.has_feature("web"):
			endpoint = str(JavaScriptBridge.eval("window.location.origin")) + "/message"
		else:
			endpoint = "http://127.0.0.1:8080/message"
	var error := http_request.request(
		endpoint,
		PackedStringArray(["Content-Type: text/plain"]),
		HTTPClient.METHOD_POST,
		"test message"
	)
	if error != OK:
		status.text = "Request failed: %s" % error

func _on_request_completed(
	result: int,
	response_code: int,
	_headers: PackedStringArray,
	body: PackedByteArray
) -> void:
	if result != HTTPRequest.RESULT_SUCCESS or response_code != 200:
		status.text = "Server request failed (HTTP %s)" % response_code
		return

	var response: Variant = JSON.parse_string(body.get_string_from_utf8())
	if not (response is Dictionary) or not (response.get("response") is String):
		status.text = "Invalid server response"
		return

	status.text = response["response"]
