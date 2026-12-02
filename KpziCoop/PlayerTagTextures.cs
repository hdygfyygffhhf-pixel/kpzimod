using System;
using System.Collections.Generic;
using System.Globalization;
using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using AndroidBitmap = Android.Graphics.Bitmap;
using AndroidCanvas = Android.Graphics.Canvas;
using AndroidPaint = Android.Graphics.Paint;

namespace KpziCoop;

internal sealed class PlayerTagTextures : IDisposable
{
    internal const int Height = 24;
    internal const int Corner = 5;
    internal const int MaxNameWidth = 154;
    private const int MaxNameCharacters = 24;
    private readonly Dictionary<long, (string Name, Texture2D Texture)> names = new(CoopSession.MaxRoomPlayers);
    private readonly Android.Graphics.Typeface typeface;
    private readonly AndroidPaint paint;
    internal GraphicsDevice Device { get; }
    internal Texture2D RoundedEnds { get; }
    internal Texture2D Pixel { get; }
    internal Texture2D Crown { get; }
    internal Texture2D Mic { get; }

    internal PlayerTagTextures(GraphicsDevice device)
    {
        Device = device;
        typeface = Android.Graphics.Typeface.Create("sans-serif-medium", Android.Graphics.TypefaceStyle.Normal)!;
        paint = new AndroidPaint(Android.Graphics.PaintFlags.AntiAlias)
        {
            Color = Android.Graphics.Color.White,
            TextSize = 15f,
        };
        paint.SetTypeface(typeface);
        RoundedEnds = MakeBackgroundEnds(device);
        Pixel = Upload(device, 1, 1, new[] { Color.White });
        Crown = Glyph(device, new[]
        {
            "x        x",
            "xx  xx  xx",
            "xx xxxx xx",
            "xxxxxxxxxx",
            " xxxxxxxx ",
            " x x  x x ",
            " xxxxxxxx ",
            " xxxxxxxx ",
        });
        Mic = Glyph(device, new[]
        {
            "   xx   ",
            "  xxxx  ",
            "  xxxx  ",
            "x xxxx x",
            "x  xx  x",
            "xx    xx",
            " xxxxxx ",
            "   xx   ",
            "  xxxx  ",
        });
    }

    internal Texture2D Name(long farmerId, string name)
    {
        if (names.TryGetValue(farmerId, out var cached) && cached.Name == name)
            return cached.Texture;
        Forget(farmerId);

        var texture = RasterName(name);
        names.Add(farmerId, (name, texture));
        return texture;
    }

    internal void Forget(long farmerId)
    {
        if (names.Remove(farmerId, out var cached))
            cached.Texture.Dispose();
    }

    private Texture2D RasterName(string name)
    {
        // Android's text shaper keeps Thai tone marks and font fallback intact
        // even when the current Stardew sprite font has no Thai glyphs.
        var cleaned = name.Replace('\n', ' ').Replace('\r', ' ').Trim();
        var text = cleaned;
        var starts = StringInfo.ParseCombiningCharacters(cleaned);
        var count = Math.Min(starts.Length, MaxNameCharacters);
        if (count < starts.Length)
            text = text[..starts[count]] + "…";
        while (paint.MeasureText(text) > MaxNameWidth && count > 1)
            text = cleaned[..starts[--count]] + "…";

        var width = Math.Clamp((int)MathF.Ceiling(paint.MeasureText(text)) + 4, 4, MaxNameWidth + 4);
        using var bitmap = AndroidBitmap.CreateBitmap(width, Height, AndroidBitmap.Config.Argb8888!);
        using var canvas = new AndroidCanvas(bitmap);
        var baseline = (Height - paint.Ascent() - paint.Descent()) * .5f;
        canvas.DrawText(text, 2f, baseline, paint);
        var argb = new int[width * Height];
        bitmap.GetPixels(argb, 0, width, 0, 0, width, Height);
        var pixels = new Color[argb.Length];
        for (int i = 0; i < argb.Length; i++)
        {
            var alpha = (byte)((uint)argb[i] >> 24);
            pixels[i] = new Color(alpha, alpha, alpha, alpha);
        }
        return Upload(Device, width, Height, pixels);
    }

    private static Texture2D MakeBackgroundEnds(GraphicsDevice device)
    {
        const int width = Corner * 2;
        var pixels = new Color[width * Height];
        for (int y = 0; y < Height; y++)
        for (int x = 0; x < width; x++)
        {
            var dx = MathF.Abs(x + .5f - Corner);
            var dy = Math.Max(MathF.Abs(y + .5f - Height * .5f) - (Height * .5f - Corner), 0);
            var opacity = Math.Clamp(Corner + .5f - MathF.Sqrt(dx * dx + dy * dy), 0f, 1f);
            var a = (byte)MathF.Round(opacity * 255);
            pixels[y * width + x] = new Color(a, a, a, a);
        }
        return Upload(device, width, Height, pixels);
    }

    private static Texture2D Glyph(GraphicsDevice device, string[] rows)
    {
        var width = rows[0].Length;
        var pixels = new Color[width * rows.Length];
        for (int y = 0; y < rows.Length; y++)
            for (int x = 0; x < width; x++)
                pixels[y * width + x] = rows[y][x] == 'x' ? Color.White : Color.Transparent;
        return Upload(device, width, rows.Length, pixels);
    }

    private static Texture2D Upload(GraphicsDevice device, int width, int height, Color[] pixels)
    {
        var texture = new Texture2D(device, width, height);
        try
        {
            texture.SetData(pixels);
            return texture;
        }
        catch
        {
            texture.Dispose();
            throw;
        }
    }

    public void Dispose()
    {
        foreach (var entry in names.Values)
            entry.Texture.Dispose();
        names.Clear();
        RoundedEnds.Dispose();
        Pixel.Dispose();
        Crown.Dispose();
        Mic.Dispose();
        paint.Dispose();
        typeface.Dispose();
    }
}
