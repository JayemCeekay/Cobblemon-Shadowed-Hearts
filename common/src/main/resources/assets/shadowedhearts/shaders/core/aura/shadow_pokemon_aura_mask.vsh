#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 HazeModelFromPosition;

out vec3 modelPosition;
out float vertexDistance;
out float vertexAlpha;
out vec2 texCoord0;

void main() {
    vec4 position = vec4(Position, 1.0);
    vec4 view = ModelViewMat * position;
    gl_Position = ProjMat * view;
    modelPosition = (HazeModelFromPosition * position).xyz;
    vertexDistance = length(view.xyz);
    vertexAlpha = Color.a;
    texCoord0 = UV0;
}
